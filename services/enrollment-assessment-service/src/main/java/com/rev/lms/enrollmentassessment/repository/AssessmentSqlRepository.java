/** Persists assessment identities, ordered module references, and the latest SQL grade cache. */
package com.rev.lms.enrollmentassessment.repository;

import com.rev.lms.enrollmentassessment.model.AssessmentReference;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Repository
public class AssessmentSqlRepository {
    private final JdbcTemplate jdbc;

    public AssessmentSqlRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Reads archived metadata too, so authorized people can still view historical scores. */
    public Optional<AssessmentReference> find(int id) {
        return jdbc
                .query(
                        "SELECT assessment_id, class_id, module_id, name, description, deleted_at"
                                + " FROM assessments WHERE assessment_id = ?",
                        (r, i) ->
                                new AssessmentReference(
                                        r.getInt(1),
                                        r.getInt(2),
                                        r.getString(3),
                                        r.getString(4),
                                        r.getString(5),
                                        r.getTimestamp(6) != null),
                        id)
                .stream()
                .findFirst();
    }

    /**
     * Appends a stable integer assessment identity and a UUID module item inside the SQL
     * transaction.
     */
    public int insert(int course, String module, String title, String description, int author) {
        var key = new GeneratedKeyHolder();
        jdbc.update(
                connection -> {
                    var statement =
                            connection.prepareStatement(
                                    "INSERT INTO assessments"
                                        + " (class_id,name,description,module_id,created_at,created_by,modified_at,modified_by)"
                                        + " VALUES (?,?,?,?,UTC_TIMESTAMP(6),?,UTC_TIMESTAMP(6),?)",
                                    Statement.RETURN_GENERATED_KEYS);
                    statement.setInt(1, course);
                    statement.setString(2, title);
                    statement.setString(3, description);
                    statement.setString(4, module);
                    statement.setInt(5, author);
                    statement.setInt(6, author);
                    return statement;
                },
                key);
        int id = Objects.requireNonNull(key.getKey()).intValue();
        return id;
    }

    /**
     * Only mutable display metadata is mirrored here; opening/closing rules are stored in Mongo.
     */
    public void update(int id, String title, String description, int author) {
        jdbc.update(
                "UPDATE assessments SET"
                        + " name=?,description=?,modified_at=UTC_TIMESTAMP(6),modified_by=? WHERE"
                        + " assessment_id=?",
                title,
                description,
                author,
                id);
    }

    public record ReferenceState(long version,Integer position) {}
    public void recordReference(int id,long version,Integer position) {
        jdbc.update("UPDATE assessments SET reference_version=?,reference_position=? WHERE assessment_id=?",version,position,id);
    }
    public ReferenceState referenceState(int id) {
        return jdbc.queryForObject("SELECT reference_version,reference_position FROM assessments WHERE assessment_id=?",
            (row,index)->new ReferenceState(row.getLong(1),row.getObject(2,Integer.class)),id);
    }

    /** Moves the original row and identity, preserving all attempt/grade references. */
    public void move(int id, String target, int author) {
        jdbc.update(
                "UPDATE assessments SET module_id=?,modified_at=UTC_TIMESTAMP(6),modified_by=?"
                        + " WHERE assessment_id=?",
                target,
                author,
                id);

    }

    /** Archives metadata instead of deleting score/feedback history through foreign keys. */
    public void archive(int id, int author) {
        jdbc.update(
                "UPDATE assessments SET"
                        + " deleted_at=UTC_TIMESTAMP(6),modified_at=UTC_TIMESTAMP(6),modified_by=?"
                        + " WHERE assessment_id=?",
                author,
                id);
    }

    /**
     * Locks the student's enrollment row to serialize concurrent starts across browser
     * tabs/servers.
     */
    public boolean lockEnrollment(int course, int student) {
        return !jdbc.queryForList(
                        "SELECT student_id FROM student_classes WHERE class_id=? AND student_id=? AND enrollment_status IN ('CONFIRMED','COMPLETED')"
                                + " FOR UPDATE",
                        Integer.class,
                        course,
                        student)
                .isEmpty();
    }

    /** Includes every enrolled student, even those with no recorded attempt. */
    public List<Map<String, Object>> roster(int course) {
        return jdbc.query("SELECT student_id FROM student_classes WHERE class_id=? AND enrollment_status IN ('CONFIRMED','COMPLETED') ORDER BY student_id",
                (r,i)-> Map.<String,Object>of("id",r.getInt(1),"name","Student #"+r.getInt(1),"email",""),course);
    }

    /**
     * Uses timestamp and attempt ID ordering to keep an older completion from replacing the latest
     * cache.
     */
    public void cacheGrade(
            int assessment,
            int student,
            String attempt,
            int earned,
            int total,
            String feedback,
            Instant submitted) {
        var existing =
                jdbc.query(
                        "SELECT submitted_at,attempt_id FROM grades WHERE assessment_id=? AND"
                                + " student_id=? FOR UPDATE",
                        (r, i) ->
                                new Object[] {r.getObject(1, LocalDateTime.class), r.getString(2)},
                        assessment,
                        student);
        if (existing.isEmpty()) {
            jdbc.update(
                    "INSERT INTO"
                        + " grades(assessment_id,student_id,point_grade,point_total,feedback,submitted_at,attempt_id)"
                        + " VALUES(?,?,?,?,?,?,?)",
                    assessment,
                    student,
                    earned,
                    total,
                    feedback,
                    LocalDateTime.ofInstant(submitted, ZoneOffset.UTC),
                    attempt);
        } else {
            // DATETIME values in the setup file are UTC clock readings, not laptop-local times.
            LocalDateTime old = (LocalDateTime) existing.getFirst()[0];
            String oldId = (String) existing.getFirst()[1];
            if (old == null
                    || submitted.isAfter(old.toInstant(ZoneOffset.UTC))
                    || submitted.equals(old.toInstant(ZoneOffset.UTC))
                            && (oldId == null || attempt.compareTo(oldId) >= 0))
                jdbc.update(
                        "UPDATE grades SET"
                            + " point_grade=?,point_total=?,feedback=?,submitted_at=?,attempt_id=?"
                            + " WHERE assessment_id=? AND student_id=?",
                        earned,
                        total,
                        feedback,
                        LocalDateTime.ofInstant(submitted, ZoneOffset.UTC),
                        attempt,
                        assessment,
                        student);
        }
    }

    /** An event row makes notification delivery idempotent when a failed SQL sync is retried. */
    public boolean claimGradeEvent(String attempt, int assessment, int student, Instant now) {
        return jdbc.update(
                        "INSERT IGNORE INTO"
                            + " assessment_grade_events(attempt_id,assessment_id,student_id,created_at,created_by)"
                            + " VALUES(?,?,?,?,?)",
                        attempt,
                        assessment,
                        student,
                        LocalDateTime.ofInstant(now, ZoneOffset.UTC),
                        student)
                == 1;
    }

    /** A stable student-row mutex serializes first-cache inserts and notification claims. */
    public void lockAssessment(int id) { jdbc.queryForList("SELECT assessment_id FROM assessments WHERE assessment_id=? FOR UPDATE", Integer.class,id); }

    public void lockStudent(int student) {
        jdbc.queryForList(
                "SELECT student_id FROM student_classes WHERE student_id=? ORDER BY class_id FOR UPDATE", Integer.class, student);
    }
}
