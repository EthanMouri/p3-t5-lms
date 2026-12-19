package com.rev.lms.review.events;

import com.rev.lms.review.model.OutboxStatus;
import com.rev.lms.review.repository.ReviewOutboxRepository;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ReviewOutboxRelay {
    private static final Logger LOGGER = LoggerFactory.getLogger(ReviewOutboxRelay.class);
    private final ReviewOutboxRepository outboxRepository;
    private final ReviewEventPublisher publisher;

    public ReviewOutboxRelay(ReviewOutboxRepository outboxRepository,
                             ReviewEventPublisher publisher) {
        this.outboxRepository = outboxRepository;
        this.publisher = publisher;
    }

    @Scheduled(fixedDelayString = "${lms.review.outbox.relay-delay-ms:1000}",
               initialDelayString = "${lms.review.outbox.relay-delay-ms:1000}")
    @Transactional
    public void publishPending() {
        for (var event : outboxRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.NEW)) {
            try {
                publisher.publish(event);
                event.setStatus(OutboxStatus.SENT);
                event.setSentAt(LocalDateTime.now(ZoneOffset.UTC));
                outboxRepository.save(event);
            } catch (RuntimeException failure) {
                LOGGER.warn("Review event {} remains pending ({})",
                        event.getEventId(), failure.getClass().getSimpleName());
                break;
            }
        }
    }
}
