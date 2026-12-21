package com.rev.lms.notificationreporting.kafka;

import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.rev.lms.notificationreporting.domain.*;
import com.rev.lms.notificationreporting.repository.*;
import com.rev.lms.notificationreporting.service.NotificationService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class NotificationEventListener {
    private static final String CONSUMER = "notification-reporting";
    private final ObjectMapper json;
    private final ProcessedEventRepository processed;
    private final NotificationService notifications;
    private final NotificationAudienceRepository audiences;
    public NotificationEventListener(ObjectMapper json,ProcessedEventRepository processed,
            NotificationService notifications,NotificationAudienceRepository audiences) {
        this.json=json; this.processed=processed; this.notifications=notifications; this.audiences=audiences;
    }

    @KafkaListener(topics={"${lms.notifications.kafka.enrollment-topic:lms.enrollment.events}","${lms.notifications.kafka.assessment-topic:lms.assessment.events}","${lms.notifications.kafka.course-topic:lms.course.events}","${lms.notifications.kafka.review-topic:lms.review.events}","${lms.notifications.kafka.content-topic:lms.content.events}"},
            groupId="${spring.kafka.consumer.group-id:notification-reporting}",containerFactory="notificationKafkaListenerContainerFactory")
    @Transactional
    public void consume(String message) {
        JsonNode envelope=json.readTree(message);
        String eventId=required(envelope,"eventId");
        java.util.UUID.fromString(eventId);
        String eventType=required(envelope,"eventType");
        if (!"1".equals(required(envelope,"schemaVersion"))) throw new IllegalArgumentException("Unsupported schema");
        Instant at=Instant.parse(required(envelope,"occurredAt"));
        JsonNode payload=envelope.path("payload");
        if (!payload.isObject()) throw new IllegalArgumentException("Missing event payload");
        if (processed.existsByEventIdAndConsumerName(eventId,CONSUMER)) return;
        String type=eventType.toLowerCase(Locale.ROOT);
        Integer learner=integer(payload,"learnerId","studentId","userId");
        Integer course=integer(payload,"courseId","classId");
        switch(type) {
            case "enrollmentconfirmed", "enrollmentcompleted" -> {
                audiences.confirm(positive(course),positive(learner));
                if ("enrollmentconfirmed".equals(type)) notifications.createSystemNotification(learner,NotificationType.ENROLLMENT,
                        "Enrollment Confirmed","You have been enrolled in the course.",eventId);
            }
            case "enrollmentrejected" -> {
                audiences.reject(positive(course),positive(learner));
                notifications.createSystemNotification(learner,NotificationType.ENROLLMENT,"Enrollment Rejected",
                        "Your enrollment request was rejected.",eventId);
            }
            case "assessmentgraded", "gradeposted" -> notifications.createSystemNotification(positive(learner),NotificationType.ASSESSMENT_SCORE,
                    "Grade Posted","A new assessment grade is available.",eventId);
            case "coursepublished" -> audiences.recordCourse(positive(course),positive(integer(payload,"teacherId")));
            case "coursearchived" -> {
                for (int member:audiences.members(positive(course))) {
                    String recipientEventId=eventId+":"+member;
                    notifications.createSystemNotification(member,NotificationType.COURSE_UPDATE,
                            "Course Archived","A course you are enrolled in has been archived.",recipientEventId);
                }
            }
            case "reviewcreated" -> {
                Integer teacher=audiences.owner(positive(course));
                if (teacher!=null) notifications.createSystemNotification(teacher,NotificationType.COURSE_UPDATE,
                        "New Course Review","A student reviewed your course.",eventId);
            }
            case "coursecompleted" -> notifications.createSystemNotification(positive(learner),NotificationType.COURSE_UPDATE,
                    "Course Completed","You completed all published lessons in your course.",eventId);
            case "coursecompletionrevoked" -> notifications.createSystemNotification(positive(learner),NotificationType.COURSE_UPDATE,
                    "Course Progress Updated","Your course is no longer marked complete.",eventId);
            case "courserequirementschanged", "enrollmentcompletionrevoked" -> { /* Record activity; enrollment eligibility remains valid. */ }
            default -> { return; }
        }
        audiences.recordActivity(eventId,eventType,at,course==null?eventId:course.toString(),learner);
        processed.save(new ProcessedEvent(eventId,CONSUMER));
    }

    private static String required(JsonNode node,String name) {
        String value=node.path(name).asString("");
        if (value.isBlank()) throw new IllegalArgumentException("Missing event field: "+name);
        return value;
    }
    private static int positive(Integer number) {
        if (number==null || number<1) throw new IllegalArgumentException("Expected positive event ID");
        return number;
    }
    private static Integer integer(JsonNode node,String... fields) {
        for (String field:fields) {
            JsonNode value=node.get(field);
            if (value!=null && !value.isNull()) return Integer.valueOf(value.asString());
        }
        return null;
    }
}
