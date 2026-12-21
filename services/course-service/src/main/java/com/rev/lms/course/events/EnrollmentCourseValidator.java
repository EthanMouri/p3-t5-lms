package com.rev.lms.course.events;

import com.rev.lms.course.model.CourseStatus;
import com.rev.lms.course.repository.CourseOutboxRepository;
import com.rev.lms.course.repository.CourseRepository;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Idempotent participant in the enrollment saga; database writes and the reply outbox share a transaction. */
@Service
public class EnrollmentCourseValidator {
    private final CourseRepository courses;
    private final CourseOutboxRepository outbox;
    private final CourseEvents events;
    private final ObjectMapper json;

    public EnrollmentCourseValidator(CourseRepository courses, CourseOutboxRepository outbox,
                                   CourseEvents events, ObjectMapper json) {
        this.courses = courses;
        this.outbox = outbox;
        this.events = events;
        this.json = json;
    }

    @Transactional
    public void validate(String key, String message) {
        JsonNode envelope = json.readTree(message);
        if (!Set.of("validatecourse", "validatecoursecommand").contains(text(envelope, "eventType").toLowerCase(java.util.Locale.ROOT))) {
            throw malformed("Unsupported command.");
        }
        if (!"1".equals(text(envelope, "schemaVersion"))) throw malformed("Unsupported command schema.");
        String commandId = UUID.fromString(text(envelope, "eventId")).toString();
        String traceId = text(envelope, "traceId");
        java.time.Instant.parse(text(envelope, "occurredAt"));
        JsonNode payload = envelope.path("payload");
        String enrollmentId = text(payload, "enrollmentId");
        if (!enrollmentId.equals(key)) throw malformed("Kafka key must match enrollmentId.");
        int courseId = Integer.parseInt(text(payload, "courseId"));
        if (courseId <= 0) throw malformed("Course ID must be positive.");
        String replyId = UUID.nameUUIDFromBytes(("course-validation:" + commandId).getBytes(StandardCharsets.UTF_8)).toString();

        if (!outbox.firstCommand(commandId)) {
            // Replay the exact original decision, not a new decision after a course changes status.
            outbox.replay(replyId);
            return;
        }

        // A row lock orders this decision with a simultaneous publication/archive.
        var course = courses.lock(courseId);
        boolean valid = course.isPresent() && course.get().courseStatus() == CourseStatus.PUBLISHED
                && !course.get().endDate().isBefore(java.time.LocalDate.now(java.time.Clock.systemUTC()));
        Map<String, Object> reply = new LinkedHashMap<>();
        reply.put("enrollmentId", enrollmentId);
        reply.put("courseId", courseId);
        reply.put("commandEventId", commandId);
        reply.put("valid", valid);
        if (payload.hasNonNull("sagaId")) reply.put("sagaId", text(payload, "sagaId"));
        if (payload.hasNonNull("learnerId")) reply.put("learnerId", text(payload, "learnerId"));
        if (!valid) reply.put("reason", course.isEmpty() ? "COURSE_NOT_FOUND" :
                course.get().courseStatus() != CourseStatus.PUBLISHED ? "COURSE_NOT_PUBLISHED" : "COURSE_CLOSED");
        events.enqueue(replyId, "Enrollment", enrollmentId, valid ? "CourseValidated" : "CourseRejected", traceId, reply);
    }

    private static String text(JsonNode source, String field) {
        String value = source.path(field).asString("");
        if (value.isBlank()) throw malformed("Missing command field: " + field);
        return value;
    }

    private static IllegalArgumentException malformed(String message) {
        return new IllegalArgumentException(message);
    }
}
