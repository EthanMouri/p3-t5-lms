package com.rev.lms.review.events;

import com.rev.lms.review.model.ReviewEligibility;
import com.rev.lms.review.repository.ProcessedEventRepository;
import com.rev.lms.review.repository.ReviewEligibilityRepository;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EnrollmentEventProcessorTest {
    private final ReviewEligibilityRepository eligibility = mock(ReviewEligibilityRepository.class);
    private final ProcessedEventRepository processed = mock(ProcessedEventRepository.class);
    private final EnrollmentEventProcessor processor =
            new EnrollmentEventProcessor(eligibility, processed);

    @Test
    void confirmedEnrollmentCreatesEligibilityAndRecordsProcessing() {
        String eventId = "7f3c2a1e-1b2d-4c3f-9a10-0a1b2c3d4e5f";
        String message = "{\"eventId\":\"" + eventId
                + "\",\"eventType\":\"EnrollmentConfirmed\",\"schemaVersion\":1"
                + ",\"occurredAt\":\"2026-12-10T09:15:02Z\",\"traceId\":\"4bf92f3577b34da6a3ce929d0e0e4736\""
                + ",\"payload\":{\"enrollmentId\":\"1\",\"learnerId\":12,\"courseId\":25}}";

        processor.process("12", message);

        verify(eligibility).save(any(ReviewEligibility.class));
        verify(processed).save(any());
    }

    @Test
    void duplicateEventIsIgnored() {
        String eventId = "7f3c2a1e-1b2d-4c3f-9a10-0a1b2c3d4e5f";
        String message = "{\"eventId\":\"" + eventId
                + "\",\"eventType\":\"EnrollmentCompleted\",\"schemaVersion\":1"
                + ",\"occurredAt\":\"2026-12-10T09:15:02Z\",\"traceId\":\"4bf92f3577b34da6a3ce929d0e0e4736\""
                + ",\"payload\":{\"learnerId\":12,\"courseId\":25}}";
        when(processed.existsById(any())).thenReturn(true);

        processor.process("12", message);

        verify(eligibility, never()).save(any());
        verify(processed, never()).save(any());
    }
}
