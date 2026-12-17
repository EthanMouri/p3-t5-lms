/** Stores only the signed-in person's private lesson/teaching checkmarks in MySQL. */
package com.rev.lms_backend.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class LessonCompletionRepository {
    private final JdbcTemplate jdbc;

    public LessonCompletionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Every read includes the viewer ID; teacher rosters never call this repository. */
    public List<String> completed(int course, int user) {
        return jdbc.queryForList(
                "SELECT c.lesson_id FROM lesson_completion c JOIN module_items i ON"
                    + " i.lesson_id=c.lesson_id AND i.class_id=c.class_id WHERE c.class_id=? AND"
                    + " c.user_id=? ORDER BY c.completed_at,c.lesson_id",
                String.class,
                course,
                user);
    }

    /**
     * Idempotently marks or unmarks one lesson, using the authenticated user for all audit values.
     */
    public void set(int course, String lesson, int user, boolean completed) {
        if (!completed) {
            jdbc.update(
                    "DELETE FROM lesson_completion WHERE class_id=? AND lesson_id=? AND user_id=?",
                    course,
                    lesson,
                    user);
            return;
        }
        jdbc.update(
                "INSERT INTO"
                    + " lesson_completion(user_id,class_id,lesson_id,completed_at,created_at,created_by,modified_at,modified_by)"
                    + " VALUES(?,?,?,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6),?,UTC_TIMESTAMP(6),?) ON"
                    + " DUPLICATE KEY UPDATE modified_at=UTC_TIMESTAMP(6),modified_by=?",
                user,
                course,
                lesson,
                user,
                user,
                user);
    }
}
