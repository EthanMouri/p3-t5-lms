package com.rev.lms.content.events;

import com.rev.lms.content.repository.ContentOutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** At-least-once delivery: after a crash between Kafka acknowledgement and Mongo update, resend the same ID. */
@Component
public class ContentOutboxRelay {
    private static final Logger LOGGER = LoggerFactory.getLogger(ContentOutboxRelay.class);
    private final ContentOutboxRepository outbox;
    private final ContentEventPublisher publisher;

    public ContentOutboxRelay(ContentOutboxRepository outbox, ContentEventPublisher publisher) {
        this.outbox = outbox;
        this.publisher = publisher;
    }

    @Scheduled(fixedDelayString = "${lms.content.outbox.relay-delay-ms:1000}",
               initialDelayString = "${lms.content.outbox.relay-delay-ms:1000}")
    public void publishPending() {
        for (var event : outbox.pending(50)) {
            try {
                publisher.publish(event);
                outbox.markSent(event.eventId());
            } catch (RuntimeException failure) {
                // Keep the unsent event available and preserve batch order for retry.
                LOGGER.warn("Content event {} remains pending ({})", event.eventId(), failure.getClass().getSimpleName());
                break;
            }
        }
    }
}
