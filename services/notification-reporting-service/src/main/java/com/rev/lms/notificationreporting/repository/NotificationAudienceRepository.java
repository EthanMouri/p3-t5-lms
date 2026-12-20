package com.rev.lms.notificationreporting.repository;

import java.util.List;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import com.rev.lms.notificationreporting.dto.ReportSummaryResponse.AuditEvent;

@Repository
public class NotificationAudienceRepository {
    private final JdbcTemplate jdbc;
    public NotificationAudienceRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Integer> members(int courseId) {
        return jdbc.queryForList("SELECT user_id FROM notification_course_members WHERE class_id=?", Integer.class, courseId);
    }
    public long enrollmentCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM notification_course_members", Long.class);
    }
    public void confirm(int courseId, int userId) {
        jdbc.update("INSERT IGNORE INTO notification_course_members(class_id,user_id) VALUES (?,?)",courseId,userId);
    }
    public void reject(int courseId, int userId) {
        jdbc.update("DELETE FROM notification_course_members WHERE class_id=? AND user_id=?",courseId,userId);
    }
    public void recordCourse(int courseId, int teacherId) {
        jdbc.update("INSERT INTO notification_course_owners(class_id,teacher_id) VALUES (?,?) ON DUPLICATE KEY UPDATE teacher_id=VALUES(teacher_id)",courseId,teacherId);
    }
    public Integer owner(int courseId) {
        return jdbc.queryForList("SELECT teacher_id FROM notification_course_owners WHERE class_id=?",Integer.class,courseId).stream().findFirst().orElse(null);
    }
    public void recordActivity(String eventId, String type, Instant at, String recordId, Integer actor) {
        jdbc.update("INSERT IGNORE INTO report_event_activity(event_id,event_type,occurred_at,record_id,actor_id) VALUES (?,?,?,?,?)",
                eventId,type,java.sql.Timestamp.from(at),recordId,actor);
    }
    public List<AuditEvent> activity() {
        return jdbc.query("SELECT event_type,occurred_at,record_id,actor_id FROM report_event_activity ORDER BY occurred_at DESC LIMIT 100",
                (rs,row) -> new AuditEvent(rs.getTimestamp("occurred_at").toInstant(), "Event", rs.getString("record_id"),
                        rs.getString("event_type"),rs.getObject("actor_id",Integer.class),null,rs.getString("event_type")));
    }
}
