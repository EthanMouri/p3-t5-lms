package com.rev.lms.review.events;

import com.rev.lms.review.model.ProcessedEvent;
import com.rev.lms.review.model.ProcessedEventId;
import com.rev.lms.review.model.ReviewEligibility;
import com.rev.lms.review.model.ReviewEligibilityId;
import com.rev.lms.review.repository.ProcessedEventRepository;
import com.rev.lms.review.repository.ReviewEligibilityRepository;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EnrolmentEventProcessor {
    private static final String CONSUMER = "review-service";
    private final ReviewEligibilityRepository eligibilityRepository;
    private final ProcessedEventRepository processedEventRepository;

    public EnrolmentEventProcessor(ReviewEligibilityRepository eligibilityRepository,
                                   ProcessedEventRepository processedEventRepository) {
        this.eligibilityRepository = eligibilityRepository;
        this.processedEventRepository = processedEventRepository;
    }

    @Transactional
    public void process(String key, String message) {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Enrolment event is empty.");
        }
        try {
            String eventId = requiredText(message, "eventId");
            UUID.fromString(eventId);
            String eventType = requiredText(message, "eventType").replace("Enrolment", "Enrollment");
            if (!requiredInteger(message, "schemaVersion").equals(1)) {
                throw new IllegalArgumentException("Unsupported enrolment event schema.");
            }
            Instant occurredAt = Instant.parse(requiredText(message, "occurredAt"));
            requiredText(message, "traceId");

            if (!eventType.equals("EnrollmentConfirmed")
                    && !eventType.equals("EnrollmentCompleted")
                    && !eventType.equals("EnrollmentRejected")) {
                return;
            }

            ProcessedEventId processedId = new ProcessedEventId(eventId, CONSUMER);
            if (processedEventRepository.existsById(processedId)) return;

            if (!message.contains("\"payload\"")) {
                throw new IllegalArgumentException("Missing enrolment event payload.");
            }
            int learnerId = positiveInteger(message, "learnerId");
            int courseId = positiveInteger(message, "courseId");
            if (!Integer.toString(learnerId).equals(key)) {
                throw new IllegalArgumentException("Enrolment event key does not match learnerId.");
            }

            if (eventType.equals("EnrollmentConfirmed") || eventType.equals("EnrollmentCompleted")) {
                ReviewEligibility eligibility = new ReviewEligibility(
                        courseId, learnerId, LocalDateTime.ofInstant(occurredAt, ZoneOffset.UTC));
                eligibilityRepository.save(eligibility);
            } else {
                eligibilityRepository.deleteById(new ReviewEligibilityId(courseId, learnerId));
            }
            processedEventRepository.save(new ProcessedEvent(eventId, CONSUMER));
        } catch (IllegalArgumentException error) {
            throw error;
        } catch (Exception error) {
            throw new IllegalArgumentException("Invalid enrolment event.", error);
        }
    }

    private static String requiredText(String source, String name) {
        Matcher matcher = Pattern.compile("\"" + Pattern.quote(name)
                + "\"\\s*:\\s*\"([^\"]+)\"").matcher(source);
        if (matcher.find()) return matcher.group(1);
        throw new IllegalArgumentException("Missing event field: " + name);
    }

    private static Integer requiredInteger(String source, String name) {
        Matcher matcher = Pattern.compile("\"" + Pattern.quote(name)
                + "\"\\s*:\\s*(\\d+)").matcher(source);
        if (matcher.find()) return Integer.parseInt(matcher.group(1));
        throw new IllegalArgumentException("Missing event field: " + name);
    }

    private static int positiveInteger(String source, String name) {
        Matcher numeric = Pattern.compile("\"" + Pattern.quote(name)
                + "\"\\s*:\\s*(\\d+)").matcher(source);
        if (numeric.find()) {
            int number = Integer.parseInt(numeric.group(1));
            if (number > 0) return number;
        }
        Matcher text = Pattern.compile("\"" + Pattern.quote(name)
                + "\"\\s*:\\s*\"([1-9][0-9]*)\"").matcher(source);
        if (text.find()) return Integer.parseInt(text.group(1));
        throw new IllegalArgumentException("Expected positive integer: " + name);
    }
}
