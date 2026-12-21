package com.rev.lms.course.events;

import com.rev.lms.course.repository.CourseOutboxRepository;
import com.rev.lms.course.repository.CourseRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EnrollmentCourseValidatorTest {
    @Test
    void rejectsPoisonBeforeRecordingProcessedCommand() {
        var courses = mock(CourseRepository.class);
        var outbox = mock(CourseOutboxRepository.class);
        var events = mock(CourseEvents.class);
        var json = new ObjectMapper();
        var validator = new EnrollmentCourseValidator(courses, outbox, events, json);
        var envelope = json.createObjectNode().put("eventId", UUID.randomUUID().toString())
                .put("eventType", "ValidateCourse").put("schemaVersion", 1)
                .put("occurredAt", Instant.now().toString()).put("traceId", "trace");
        var payload = envelope.putObject("payload").put("enrollmentId", "enrollment").put("courseId", 25);

        assertThrows(RuntimeException.class, () -> validator.validate("enrollment", "{broken"));
        envelope.put("eventType", "Other");
        assertThrows(IllegalArgumentException.class, () -> validator.validate("enrollment", envelope.toString()));
        envelope.put("eventType", "ValidateCourse").put("schemaVersion", 2);
        assertThrows(IllegalArgumentException.class, () -> validator.validate("enrollment", envelope.toString()));
        envelope.put("schemaVersion", 1);
        assertThrows(IllegalArgumentException.class, () -> validator.validate("different", envelope.toString()));
        payload.put("courseId", 0);
        assertThrows(IllegalArgumentException.class, () -> validator.validate("enrollment", envelope.toString()));
        payload.remove("courseId");
        assertThrows(IllegalArgumentException.class, () -> validator.validate("enrollment", envelope.toString()));
        verifyNoInteractions(courses, outbox, events);
    }
}
