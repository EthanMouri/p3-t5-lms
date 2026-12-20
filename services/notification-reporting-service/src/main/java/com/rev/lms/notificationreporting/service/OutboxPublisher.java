package com.rev.lms.notificationreporting.service;

import com.rev.lms.notificationreporting.domain.OutboxEvent;
import com.rev.lms.notificationreporting.repository.OutboxEventRepository;
import java.util.UUID;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OutboxPublisher {
    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafka;

    public OutboxPublisher(OutboxEventRepository repository, KafkaTemplate<String, String> kafka) {
        this.repository = repository;
        this.kafka = kafka;
    }

    @Scheduled(fixedDelayString = "${notification-reporting.outbox.publish-delay-ms:10000}")
    @Transactional
    public void publish() {
        for (OutboxEvent event : repository.findTop100ByStatusOrderByCreatedAtAsc("NEW")) {
            kafka.send("lms.notification.events", event.getId().toString(), event.getPayload())
                    .whenComplete((result, error) -> {
                        if (error == null) {
                            event.markSent();
                            repository.save(event);
                        }
                    });
        }
    }
}
