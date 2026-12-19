package com.rev.lms.content.events;

import com.rev.lms.content.repository.ContentOutboxRepository;
import com.rev.lms.content.repository.ContentOutboxRepository.PendingEvent;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;

class ContentOutboxRelayTest {
    private final PendingEvent first = new PendingEvent("event-1", "12", "{}");
    private final PendingEvent second = new PendingEvent("event-2", "12", "{}");
    private ContentOutboxRepository outbox;
    private ContentEventPublisher publisher;
    private ContentOutboxRelay relay;

    @BeforeEach
    void setup() {
        outbox = mock(ContentOutboxRepository.class);
        publisher = mock(ContentEventPublisher.class);
        relay = new ContentOutboxRelay(outbox, publisher);
        when(outbox.pending(50)).thenReturn(List.of(first, second));
    }

    @Test
    void acknowledgementPrecedesSentStatusForEachEvent() {
        relay.publishPending();
        var order = inOrder(publisher, outbox);
        order.verify(publisher).publish(first);
        order.verify(outbox).markSent(first.eventId());
        order.verify(publisher).publish(second);
        order.verify(outbox).markSent(second.eventId());
    }

    @Test
    void brokerFailureKeepsEventPendingAndDoesNotSkipAhead() {
        doThrow(new IllegalStateException("Broker unavailable")).when(publisher).publish(first);
        relay.publishPending();
        verify(outbox, never()).markSent(anyString());
        verify(publisher, never()).publish(second);
    }

    @Test
    void failureAfterKafkaAcknowledgementRetriesExactlyTheSameEventId() {
        doThrow(new IllegalStateException("Mongo unavailable")).doNothing().when(outbox).markSent(first.eventId());
        relay.publishPending();
        relay.publishPending();
        verify(publisher, times(2)).publish(first);
        verify(outbox, times(2)).markSent(first.eventId());
        verify(publisher).publish(second);
    }
}
