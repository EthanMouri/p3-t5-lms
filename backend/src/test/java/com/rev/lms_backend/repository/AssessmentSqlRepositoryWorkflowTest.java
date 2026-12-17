package com.rev.lms_backend.repository;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

public class AssessmentSqlRepositoryWorkflowTest {
    private JdbcTemplate jdbc;
    private AssessmentSqlRepository repository;

    @BeforeEach
    void setUp() {
        jdbc = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", ""));
        repository = new AssessmentSqlRepository(jdbc);
        jdbc.execute("""
                CREATE ALIAS UTC_TIMESTAMP FOR
                "com.rev.lms_backend.repository.AssessmentSqlRepositoryWorkflowTest.utcTimestamp"
                """);
        jdbc.execute("""
                CREATE TABLE assessments(
                    assessment_id INT AUTO_INCREMENT PRIMARY KEY,
                    class_id INT, name VARCHAR(255), description VARCHAR(1000),
                    module_id VARCHAR(36), created_at TIMESTAMP, created_by INT,
                    modified_at TIMESTAMP, modified_by INT, deleted_at TIMESTAMP)
                """);
        jdbc.execute("""
                CREATE TABLE module_items(
                    item_id VARCHAR(36) PRIMARY KEY, class_id INT, module_id VARCHAR(36),
                    kind VARCHAR(20), lesson_id VARCHAR(36), assessment_id INT, position INT)
                """);
        jdbc.execute("CREATE TABLE student_classes(class_id INT, student_id INT)");
        jdbc.execute("""
                CREATE TABLE users(
                    user_id INT PRIMARY KEY, first_name VARCHAR(80), lastname VARCHAR(80),
                    email VARCHAR(120))
                """);
        jdbc.execute("""
                CREATE TABLE grades(
                    assessment_id INT, student_id INT, point_grade INT, point_total INT,
                    feedback VARCHAR(500), submitted_at TIMESTAMP, attempt_id VARCHAR(36),
                    PRIMARY KEY(assessment_id, student_id))
                """);
        jdbc.execute("""
                CREATE TABLE assessment_grade_events(
                    attempt_id VARCHAR(36) PRIMARY KEY, assessment_id INT, student_id INT,
                    created_at TIMESTAMP, created_by INT)
                """);
    }

    @Test
    void assessmentIdentityAndModuleItemRemainStableThroughUpdateMoveAndArchive() {
        jdbc.update(
                "INSERT INTO module_items(item_id,class_id,module_id,kind,position) VALUES(?,2,?,'LESSON',2)",
                UUID.randomUUID().toString(), "module-a");

        int id = repository.insert(2, "module-a", "Quiz", "Description", 8);

        assertEquals("Quiz", repository.find(id).orElseThrow().title());
        assertEquals(3, jdbc.queryForObject(
                "SELECT position FROM module_items WHERE assessment_id=?", Integer.class, id));
        repository.update(id, "Updated", "Changed", 9);
        repository.move(id, "module-b", 10);
        assertEquals("module-b", repository.find(id).orElseThrow().moduleId());
        assertEquals("module-b", jdbc.queryForObject(
                "SELECT module_id FROM module_items WHERE assessment_id=?", String.class, id));

        repository.archive(id, 11);

        assertTrue(repository.find(id).orElseThrow().archived());
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM module_items WHERE assessment_id=?", Integer.class, id));
    }

    @Test
    void enrollmentLockAndRosterIncludeEnrolledStudentsWithoutAttempts() {
        jdbc.update("INSERT INTO student_classes VALUES(2,4),(2,5)");
        jdbc.update("INSERT INTO users VALUES(4,'Ada','Lovelace','ada@example.com'),(5,'Grace','Hopper','grace@example.com')");

        assertTrue(repository.lockEnrollment(2, 4));
        assertFalse(repository.lockEnrollment(2, 6));
        var roster = repository.roster(2);
        assertEquals(2, roster.size());
        assertEquals("Grace Hopper", roster.getFirst().get("name"));
        assertEquals("grace@example.com", roster.getFirst().get("email"));
    }

    @Test
    void gradeCacheInsertsNewerScoresAndUsesAttemptIdAsTimestampTieBreaker() {
        Instant first = Instant.parse("2026-12-01T10:00:00Z");
        repository.cacheGrade(7, 4, "attempt-b", 2, 5, "First", first);
        repository.cacheGrade(7, 4, "attempt-a", 1, 5, "Older id", first);
        assertEquals("attempt-b", jdbc.queryForObject(
                "SELECT attempt_id FROM grades WHERE assessment_id=7 AND student_id=4",
                String.class));

        repository.cacheGrade(7, 4, "attempt-c", 4, 5, "Later id", first);
        assertEquals("attempt-c", jdbc.queryForObject(
                "SELECT attempt_id FROM grades WHERE assessment_id=7 AND student_id=4",
                String.class));

        Instant later = first.plusSeconds(60);
        repository.cacheGrade(7, 4, "attempt-d", 5, 5, "Latest", later);
        assertEquals(5, jdbc.queryForObject(
                "SELECT point_grade FROM grades WHERE assessment_id=7 AND student_id=4",
                Integer.class));
        assertEquals(LocalDateTime.ofInstant(later, ZoneOffset.UTC), jdbc.queryForObject(
                "SELECT submitted_at FROM grades WHERE assessment_id=7 AND student_id=4",
                LocalDateTime.class));
    }

    @Test
    void gradeCacheRepairsMissingLegacyTimestampAndAttemptId() {
        Instant now = Instant.parse("2026-12-01T10:00:00Z");
        LocalDateTime clock = LocalDateTime.ofInstant(now, ZoneOffset.UTC);
        jdbc.update(
                "INSERT INTO grades VALUES(8,4,1,5,'Legacy',NULL,NULL),"
                        + "(9,4,1,5,'Legacy',?,NULL)",
                clock);

        repository.cacheGrade(8, 4, "attempt-a", 2, 5, "Repaired time", now);
        repository.cacheGrade(9, 4, "attempt-b", 3, 5, "Repaired id", now);

        assertEquals("attempt-a", jdbc.queryForObject(
                "SELECT attempt_id FROM grades WHERE assessment_id=8 AND student_id=4",
                String.class));
        assertEquals("attempt-b", jdbc.queryForObject(
                "SELECT attempt_id FROM grades WHERE assessment_id=9 AND student_id=4",
                String.class));
    }

    @Test
    void gradeEventClaimIsIdempotentAndStudentCanBeLocked() {
        Instant now = Instant.parse("2026-12-01T10:00:00Z");

        assertTrue(repository.claimGradeEvent("attempt", 7, 4, now));
        assertFalse(repository.claimGradeEvent("attempt", 7, 4, now));
        assertDoesNotThrow(() -> repository.lockStudent(4));
    }

    public static Timestamp utcTimestamp(int precision) {
        return Timestamp.from(Instant.parse("2026-12-01T10:00:00Z"));
    }
}
