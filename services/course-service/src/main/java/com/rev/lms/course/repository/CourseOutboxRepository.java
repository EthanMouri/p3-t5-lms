package com.rev.lms.course.repository;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CourseOutboxRepository {
    public record PendingEvent(String eventId, String aggregateType, String aggregateId,
                               String envelope) {}
    private final JdbcTemplate jdbc;
    public CourseOutboxRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void enqueue(String id, String aggregateType, String key, String eventType, String envelope) {
        jdbc.update("""
            INSERT INTO outbox_events (event_id, aggregate_type, aggregate_id, event_type, payload)
            VALUES (?, ?, ?, ?, ?)
            """, id, aggregateType, key, eventType, envelope);
    }

    /** A duplicate command reuses the original outbox payload and event ID. */
    public boolean firstCommand(String commandId) {
        return jdbc.update("""
            INSERT IGNORE INTO processed_events (event_id, consumer_name)
            VALUES (?, 'course-service-enrollment-validation')
            """, commandId) == 1;
    }

    public void replay(String eventId) {
        jdbc.update("UPDATE outbox_events SET status = 'NEW', sent_at = NULL WHERE event_id = ?", eventId);
    }

    /** Serialize relays against each other; a failed Kafka acknowledgement rolls back the send marker. */
    public List<PendingEvent> pending() {
        return jdbc.query("""
            SELECT event_id, aggregate_type, aggregate_id, payload FROM outbox_events
            WHERE status = 'NEW' ORDER BY created_at, event_id LIMIT 50 FOR UPDATE
            """, (row, number) -> new PendingEvent(row.getString("event_id"), row.getString("aggregate_type"),
                row.getString("aggregate_id"), row.getString("payload")));
    }

    public void sent(String eventId) {
        jdbc.update("UPDATE outbox_events SET status = 'SENT', sent_at = UTC_TIMESTAMP(6) WHERE event_id = ?", eventId);
    }
}
