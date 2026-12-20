package com.rev.lms.review.events;

import com.rev.lms.review.model.*;
import com.rev.lms.review.repository.*;
import java.time.*;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class EnrollmentEventProcessor {
    private static final String CONSUMER = "review-service";
    private final ReviewEligibilityRepository eligibilityRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final ObjectMapper json = new ObjectMapper();
    public EnrollmentEventProcessor(ReviewEligibilityRepository eligibilityRepository, ProcessedEventRepository processedEventRepository) {
        this.eligibilityRepository = eligibilityRepository;
        this.processedEventRepository = processedEventRepository;
    }

    @Transactional
    public void process(String key, String message) {
        if (message == null || message.isBlank()) throw new IllegalArgumentException("Enrollment event is empty.");
        JsonNode envelope = json.readTree(message);
        String eventId = UUID.fromString(required(envelope,"eventId")).toString();
        String type = required(envelope,"eventType").toLowerCase(Locale.ROOT);
        if (!"1".equals(required(envelope,"schemaVersion"))) throw new IllegalArgumentException("Unsupported enrollment schema.");
        Instant at = Instant.parse(required(envelope,"occurredAt"));
        required(envelope,"traceId");
        if (!java.util.Set.of("enrollmentconfirmed","enrollmentcompleted","enrollmentrejected").contains(type)) return;
        if (processedEventRepository.existsById(new ProcessedEventId(eventId,CONSUMER))) return;
        JsonNode payload = envelope.path("payload");
        int learnerId = positive(payload,"learnerId");
        int courseId = positive(payload,"courseId");
        String enrollmentId = payload.path("enrollmentId").asString("");
        if (!Integer.toString(learnerId).equals(key) && (enrollmentId.isBlank() || !enrollmentId.equals(key)))
            throw new IllegalArgumentException("Enrollment event key does not match.");
        if ("enrollmentrejected".equals(type)) {
            eligibilityRepository.deleteById(new ReviewEligibilityId(courseId,learnerId));
        } else {
            ReviewEligibility eligibility = new ReviewEligibility(courseId,learnerId,LocalDateTime.ofInstant(at,ZoneOffset.UTC));
            if (!enrollmentId.isBlank()) eligibility.setEnrollmentId(enrollmentId);
            else eligibilityRepository.findById(new ReviewEligibilityId(courseId,learnerId))
                    .ifPresent(old -> eligibility.setEnrollmentId(old.getEnrollmentId()));
            eligibilityRepository.save(eligibility);
        }
        processedEventRepository.save(new ProcessedEvent(eventId,CONSUMER));
    }
    private static String required(JsonNode node,String name) {
        String value = node.path(name).asString("");
        if (value.isBlank()) throw new IllegalArgumentException("Missing event field: "+name);
        return value;
    }
    private static int positive(JsonNode node,String name) {
        int id = Integer.parseInt(required(node,name));
        if (id < 1) throw new IllegalArgumentException("Invalid ID: "+name);
        return id;
    }
}
