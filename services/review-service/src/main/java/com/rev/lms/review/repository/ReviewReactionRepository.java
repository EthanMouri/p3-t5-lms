package com.rev.lms.review.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ReviewReactionRepository {
    private final JdbcTemplate jdbc;
    public ReviewReactionRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public String find(int reviewer, int course, int actor) {
        return jdbc.queryForList("SELECT reaction FROM review_reactions WHERE review_user_id=? AND class_id=? AND reacting_user_id=?",
                String.class, reviewer, course, actor).stream().findFirst().orElse(null);
    }

    public void clear(int reviewer, int course) {
        jdbc.update("DELETE FROM review_reactions WHERE review_user_id=? AND class_id=?", reviewer, course);
    }

    public void set(int reviewer, int course, int actor, String reaction) {
        if (reaction == null) {
            jdbc.update("DELETE FROM review_reactions WHERE review_user_id=? AND class_id=? AND reacting_user_id=?", reviewer, course, actor);
        } else {
            jdbc.update("""
                INSERT INTO review_reactions (review_user_id,class_id,reacting_user_id,reaction) VALUES (?,?,?,?)
                ON DUPLICATE KEY UPDATE reaction=VALUES(reaction)
                """, reviewer, course, actor, reaction);
        }
    }
}
