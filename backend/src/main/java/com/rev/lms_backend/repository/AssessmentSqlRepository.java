/** Persists assessment identities, ordered module references, and the latest SQL grade cache. */
package com.rev.lms_backend.repository;

import com.rev.lms_backend.model.AssessmentReference;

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
        Integer position =
                jdbc.queryForObject(
                        "SELECT COALESCE(MAX(position),-1)+1 FROM module_items WHERE class_id=? AND"
                                + " module_id=?",
                        Integer.class,
                        course,
                        module);
        jdbc.update(
                "INSERT INTO"
                    + " module_items(item_id,class_id,module_id,kind,lesson_id,assessment_id,position)"
                    + " VALUES(?,?,?,'ASSESSMENT',NULL,?,?)",
                UUID.randomUUID().toString(),
                course,
                module,
                id,
                position == null ? 0 : position);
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

    /** Moves the original row and identity, preserving all attempt/grade references. */
    public void move(int id, String target, int author) {
        jdbc.update(
                "UPDATE assessments SET module_id=?,modified_at=UTC_TIMESTAMP(6),modified_by=?"
                        + " WHERE assessment_id=?",
                target,
                author,
                id);
        jdbc.update(
                "UPDATE module_items SET module_id=? WHERE assessment_id=? AND kind='ASSESSMENT'",
                target,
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
        jdbc.update("DELETE FROM module_items WHERE assessment_id=? AND kind='ASSESSMENT'", id);
    }

    /**
     * Locks the student's enrollment row to serialize concurrent starts across browser
     * tabs/servers.
     */
    public boolean lockEnrollment(int course, int student) {
        return !jdbc.queryForList(
                        "SELECT student_id FROM student_classes WHERE class_id=? AND student_id=?"
                                + " FOR UPDATE",
                        Integer.class,
                        course,
                        student)
                .isEmpty();
    }

    /** Includes every enrolled student, even those with no recorded attempt. */
    public List<Map<String, Object>> roster(int course) {
        return jdbc.query(
                "SELECT u.user_id,u.first_name,u.lastname,u.email FROM student_classes sc JOIN"
                        + " users u ON u.user_id=sc.student_id WHERE sc.class_id=? ORDER BY"
                        + " u.lastname,u.first_name,u.user_id",
                (r, i) ->
                        Map.<String, Object>of(
                                "id",
                                r.getInt(1),
                                "name",
                                r.getString(2) + " " + r.getString(3),
                                "email",
                                r.getString(4)),
                course);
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
    public void lockStudent(int student) {
        jdbc.queryForList(
                "SELECT user_id FROM users WHERE user_id=? FOR UPDATE", Integer.class, student);
    }
}
