package com.rev.lms.content.events;

import com.rev.lms.content.repository.CourseReferenceRepository;
import com.rev.lms.content.repository.ProcessedCourseEventRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.bson.json.JsonMode;
import org.bson.json.JsonWriterSettings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class CourseEventProcessorEdgeCasesTest {
    private final CourseReferenceRepository courses = mock(CourseReferenceRepository.class);
    private final ProcessedCourseEventRepository processed = mock(ProcessedCourseEventRepository.class);
    private final MongoTransactionManager manager = mock(MongoTransactionManager.class);
    private CourseEventProcessor processor;
    private static final Instant WHEN = Instant.parse("2026-01-01T00:00:00Z");
    private static final JsonWriterSettings JSON = JsonWriterSettings.builder().outputMode(JsonMode.EXTENDED).build();

    @BeforeEach void setup() {
        when(manager.getTransaction(any())).thenAnswer(call -> new SimpleTransactionStatus());
        processor = new CourseEventProcessor(courses, processed, manager);
    }

    private Document event(Object courseId) {
        return new Document("eventId", UUID.randomUUID().toString())
                .append("eventType", "CoursePublished").append("schemaVersion", 1)
                .append("occurredAt", WHEN.toString()).append("traceId", "test-trace")
                .append("payload", new Document("courseId", courseId));
    }

    private void invalid(Document event) {
        assertThrows(IllegalArgumentException.class, () -> processor.process("25", event.toJson(JSON)));
    }

    @Test void ignoresUnownedEventAndRejectsEmptyAndIncompleteEnvelopes() {
        assertThrows(IllegalArgumentException.class, () -> processor.process("25", null));
        assertThrows(IllegalArgumentException.class, () -> processor.process("25", "  "));
        processor.process("25", event(25).append("eventType", "UnrelatedEvent").toJson(JSON));
        for (Object type : new Object[]{null, 1, " "}) invalid(event(25).append("eventType", type));
        for (Object field : new Object[]{null, 42, " "}) invalid(event(25).append("traceId", field));
        invalid(event(25).append("eventId", "1-1-1-1-1"));
        invalid(event(25).append("schemaVersion", 2));
        invalid(event(25).append("payload", null));
        verifyNoInteractions(courses, processed, manager);
    }

    @Test void acceptsCanonicalStringAndLongIdsAndVersions() {
        for (Object id : List.of(25L, "25", 25)) {
            Document event = event(id).append("schemaVersion", id instanceof Long ? 1L : id instanceof String ? "1" : 1);
            String eventId = event.getString("eventId");
            processor.process("25", event.toJson(JSON));
            verify(courses).applyCourseEvent(25, "PUBLISHED", WHEN, eventId);
            verify(processed).record(eventId, 25);
        }
    }

    @Test void rejectsOutOfRangeNoncanonicalAndWrongTypeIds() {
        for (Object id : new Object[]{null, 0, -1, 0L, -1L, ((long) Integer.MAX_VALUE)+1,
                25.5, true, "025", "0", "-25", "not-a-number", "99999999999999999999"}) {
            invalid(event(id));
        }
        verifyNoInteractions(courses, processed, manager);
    }
}
