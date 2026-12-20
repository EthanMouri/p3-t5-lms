package com.rev.lms.review.events;
import com.rev.lms.review.model.*;
import com.rev.lms.review.repository.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class EnrollmentEventValidationTest {
    private String message(String type,String payload) {
        return "{\"eventId\":\""+UUID.randomUUID()+"\",\"eventType\":\""+type+"\",\"schemaVersion\":1,\"occurredAt\":\"2026-01-01T00:00:00Z\",\"traceId\":\"trace\",\"payload\":"+payload+"}";
    }
    @Test void validatesEnvelopeAndPreservesExistingEnrollmentIdentifier() {
        var eligibility=mock(ReviewEligibilityRepository.class);var processed=mock(ProcessedEventRepository.class);
        var processor=new EnrollmentEventProcessor(eligibility,processed);
        String valid=message("EnrollmentConfirmed","{\"learnerId\":31,\"courseId\":2,\"enrollmentId\":\"e1\"}");
        for(String invalid:Arrays.asList(null," ",valid.replace("\"schemaVersion\":1","\"schemaVersion\":2"),valid.replace("\"traceId\":\"trace\"","\"traceId\":\"\""),valid.replace("\"learnerId\":31","\"learnerId\":0"))) {
            assertThrows(IllegalArgumentException.class,()->processor.process("31",invalid));
        }
        assertThrows(IllegalArgumentException.class,()->processor.process("bad",valid));
        assertThrows(IllegalArgumentException.class,()->processor.process("bad",message("EnrollmentConfirmed","{\"learnerId\":31,\"courseId\":2}")));
        processor.process("31",message("Unrelated","{}"));verifyNoInteractions(eligibility);
        processor.process("e1",valid);
        var old=new ReviewEligibility(2,31,LocalDateTime.now());old.setEnrollmentId("e1");
        when(eligibility.findById(new ReviewEligibilityId(2,31))).thenReturn(Optional.of(old));
        processor.process("31",message("EnrollmentCompleted","{\"learnerId\":31,\"courseId\":2}"));
        var captured=ArgumentCaptor.forClass(ReviewEligibility.class);verify(eligibility,times(2)).save(captured.capture());
        assertEquals("e1",captured.getValue().getEnrollmentId());assertEquals(31,captured.getValue().getUserId());
        assertEquals(2,captured.getValue().getClassId());
        processor.process("e1",message("EnrollmentRejected","{\"learnerId\":31,\"courseId\":2,\"enrollmentId\":\"e1\"}"));
        verify(eligibility).deleteById(new ReviewEligibilityId(2,31));
        verify(processed,times(3)).save(any(ProcessedEvent.class));
    }
}
