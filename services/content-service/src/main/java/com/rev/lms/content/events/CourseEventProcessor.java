package com.rev.lms.content.events;

import com.rev.lms.content.repository.CourseReferenceRepository;
import com.rev.lms.content.repository.ProcessedCourseEventRepository;
import java.time.Instant;
import java.util.UUID;
import org.bson.Document;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Applies only supported course events, ignoring duplicates and stale publication events. */
@Service
public class CourseEventProcessor {
    private final CourseReferenceRepository courses;
    private final ProcessedCourseEventRepository processed;
    private final TransactionTemplate transactions;

    public CourseEventProcessor(CourseReferenceRepository courses, ProcessedCourseEventRepository processed,
                                MongoTransactionManager manager) {
        this.courses = courses;
        this.processed = processed;
        this.transactions = new TransactionTemplate(manager);
    }

    public void process(String key, String message) {
        if (message == null || message.isBlank()) throw new IllegalArgumentException("Course event is empty.");
        Document envelope = Document.parse(message);
        String type = requiredText(envelope, "eventType");
        String status = switch (type) {
            case "CoursePublished" -> "PUBLISHED";
            case "CourseArchived" -> "ARCHIVED";
            default -> null; // Other well-formed event types are not owned by this consumer.
        };
        if (status == null) return;

        String eventId = requiredText(envelope, "eventId");
        if (!UUID.fromString(eventId).toString().equalsIgnoreCase(eventId)) throw new IllegalArgumentException("Invalid event ID.");
        eventId = eventId.toLowerCase(java.util.Locale.ROOT);
        if (positiveInteger(envelope.get("schemaVersion")) != 1) {
            throw new IllegalArgumentException("Unsupported course event schema.");
        }
        Instant occurredAt = Instant.parse(requiredText(envelope, "occurredAt"));
        requiredText(envelope, "traceId");
        Document payload = envelope.get("payload", Document.class);
        if (payload == null) throw new IllegalArgumentException("Missing course event payload.");
        int courseId = positiveInteger(payload.get("courseId"));
        if (!Integer.toString(courseId).equals(key)) {
            throw new IllegalArgumentException("Course event key does not match courseId.");
        }

        String deduplicationId = eventId;
        transactions.executeWithoutResult(transaction -> {
            if (processed.alreadyProcessed(deduplicationId)) return;
            courses.applyCourseEvent(courseId, status, occurredAt, deduplicationId);
            processed.record(deduplicationId, courseId);
        });
        // No manual offset commit here. The RECORD acknowledgement follows successful return.
    }

    private static String requiredText(Document source, String name) {
        Object value = source.get(name);
        if (value instanceof String text && !text.isBlank()) return text;
        throw new IllegalArgumentException("Missing event field: " + name);
    }

    private static int positiveInteger(Object value) {
        if (value instanceof Integer integer && integer > 0) return integer;
        if (value instanceof Long number && number > 0 && number <= Integer.MAX_VALUE) return number.intValue();
        // The HLD examples represent IDs as strings; accept canonical numeric strings too.
        if (value instanceof String text && text.matches("[1-9][0-9]*")) {
            return Integer.parseInt(text);
        }
        throw new IllegalArgumentException("Expected a positive integer event field.");
    }
}
