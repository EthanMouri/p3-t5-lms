package com.rev.lms.course.events;

import com.rev.lms.course.repository.CourseOutboxRepository;
import com.rev.lms.course.repository.CourseOutboxRepository.PendingEvent;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CourseOutboxRelayTest {
    @SuppressWarnings("unchecked")
    @Test
    void routingAndAcknowledgementFailureNeverMarkUnsentEvents() throws Exception {
        var outbox = mock(CourseOutboxRepository.class);
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        var relay = new CourseOutboxRelay(outbox, kafka, "events", "replies");
        var course = new PendingEvent("course-id", "Course", "25", "{\"event\":1}");
        var enrollment = new PendingEvent("reply-id", "Enrollment", "enrollment", "{\"event\":2}");
        when(outbox.pending()).thenReturn(List.of(course, enrollment));
        when(kafka.send("events", "25", course.envelope())).thenReturn(CompletableFuture.completedFuture(null));
        when(kafka.send("replies", "enrollment", enrollment.envelope())).thenReturn(CompletableFuture.completedFuture(null));
        relay.publishPending();
        verify(outbox).sent("course-id");
        verify(outbox).sent("reply-id");

        clearInvocations(outbox);
        when(kafka.send("events", "25", course.envelope()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("test broker failure")));
        assertThrows(IllegalStateException.class, relay::publishPending);
        verify(outbox, never()).sent(anyString());

        CompletableFuture<SendResult<String, String>> timeout = mock(CompletableFuture.class);
        when(timeout.get(15, TimeUnit.SECONDS)).thenThrow(new TimeoutException());
        when(kafka.send("events", "25", course.envelope())).thenReturn(timeout);
        assertThrows(IllegalStateException.class, relay::publishPending);
        verify(outbox, never()).sent(anyString());

        CompletableFuture<SendResult<String, String>> interrupted = mock(CompletableFuture.class);
        when(interrupted.get(15, TimeUnit.SECONDS)).thenThrow(new InterruptedException());
        when(kafka.send("events", "25", course.envelope())).thenReturn(interrupted);
        try {
            assertThrows(IllegalStateException.class, relay::publishPending);
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
        verify(outbox, never()).sent(anyString());
    }
}
