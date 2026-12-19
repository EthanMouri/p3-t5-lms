package com.rev.lms.notificationreporting.kafka;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rev.lms.notificationreporting.domain.NotificationType;
import com.rev.lms.notificationreporting.domain.ProcessedEvent;
import com.rev.lms.notificationreporting.repository.ProcessedEventRepository;
import com.rev.lms.notificationreporting.service.NotificationService;

@Component
public class NotificationEventListener {
    private static final String CONSUMER = "notification-reporting";
    private final ObjectMapper objectMapper;
    private final ProcessedEventRepository processedEvents;
    private final NotificationService notificationService;

    public NotificationEventListener(ObjectMapper objectMapper,
                                     ProcessedEventRepository processedEvents,
                                     NotificationService notificationService) {
        this.objectMapper = objectMapper;
        this.processedEvents = processedEvents;
        this.notificationService = notificationService;
    }

    @KafkaListener(topics = {
            "lms.enrollment.events",
            "lms.assessment.events",
            "lms.course.events",
            "lms.review.events"
    }, groupId = "notification-reporting")
    @Transactional
    public void consume(String message) {
        try {
            JsonNode envelope = objectMapper.readTree(message);
            String eventId = text(envelope, "eventId");
            String eventType = text(envelope, "eventType");
            if (eventId == null || eventId.isBlank() || eventType == null) return;
            if (processedEvents.existsByEventIdAndConsumerName(eventId, CONSUMER)) return;

            JsonNode payload = envelope.has("payload") ? envelope.get("payload") : envelope;
            Integer recipientId = integer(payload, "learnerId", "studentId", "userId");
            if (recipientId != null) {
                switch (eventType) {
                    case "enrollmentConfirmed" -> notificationService.createSystemNotification(recipientId,
                            NotificationType.ENROLLMENT,
                            "enrollment Confirmed",
                            "You have been enrolled in the course.",
                            eventId);
                    case "enrollmentRejected" -> notificationService.createSystemNotification(recipientId,
                            NotificationType.ENROLLMENT,
                            "enrollment Rejected",
                            "Your enrollment request was rejected.",
                            eventId);
                    case "AssessmentGraded" -> notificationService.createSystemNotification(recipientId,
                            NotificationType.ASSESSMENT_SCORE,
                            "Grade Posted",
                            "A new assessment grade is available.",
                            eventId);
                    default -> { }
                }
            }
            processedEvents.save(new ProcessedEvent(eventId, CONSUMER));
        } catch (Exception exception) {
            throw new IllegalArgumentException("Invalid notification event", exception);
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private static Integer integer(JsonNode node, String... fields) {
        for (String field : fields) {
            JsonNode value = node.get(field);
            if (value != null && value.isIntegralNumber()) return value.intValue();
            if (value != null && value.isTextual()) {
                try { return Integer.valueOf(value.asText()); } catch (NumberFormatException ignored) {}
            }
        }
        return null;
    }
}
