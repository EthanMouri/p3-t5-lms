package com.rev.lms.course.events;

import com.rev.lms.course.model.Course;
import com.rev.lms.course.repository.CourseOutboxRepository;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** Envelopes match the Project 3 HLD and the Content Service consumer. */
@Component
public class CourseEvents {
    private final CourseOutboxRepository outbox;
    private final ObjectMapper json;
    public CourseEvents(CourseOutboxRepository outbox, ObjectMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    public void lifecycle(Course course, String type) {
        String id = UUID.randomUUID().toString();
        enqueue(id, "Course", Integer.toString(course.classId()), type,
                UUID.randomUUID().toString().replace("-", ""),
                Map.of("courseId", course.classId(), "teacherId", course.teacherId(),
                        "title", course.className(), "courseStatus", course.courseStatus().name()));
    }

    public void enqueue(String id, String aggregateType, String key, String type,
                        String traceId, Object payload) {
        String envelope = json.writeValueAsString(Map.of(
                "eventId", id, "eventType", type, "schemaVersion", 1,
                "occurredAt", Instant.now().toString(), "traceId", traceId, "payload", payload));
        outbox.enqueue(id, aggregateType, key, type, envelope);
    }
}
