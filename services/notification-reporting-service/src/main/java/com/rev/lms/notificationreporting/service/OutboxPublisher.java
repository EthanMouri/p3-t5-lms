package com.rev.lms.notificationreporting.service;

import com.rev.lms.notificationreporting.domain.OutboxEvent;
import com.rev.lms.notificationreporting.repository.OutboxEventRepository;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Component
public class OutboxPublisher {
    private final OutboxEventRepository repository;
    private final KafkaTemplate<String,String> kafka;
    private final ObjectMapper json;
    private final String topic;
    public OutboxPublisher(OutboxEventRepository repository,KafkaTemplate<String,String> kafka,ObjectMapper json, @org.springframework.beans.factory.annotation.Value("${lms.notifications.kafka.outbox-topic:lms.notification.events}") String topic) {
        this.repository=repository; this.kafka=kafka; this.json=json; this.topic=topic;
    }
    @Scheduled(fixedDelayString="${notification-reporting.outbox.publish-delay-ms:10000}")
    @Transactional
    public void publish() {
        for (OutboxEvent event:repository.findTop100ByStatusOrderByCreatedAtAsc("NEW")) {
            var envelope=Map.of("eventId",event.getId().toString(),"eventType",event.getEventType(),"schemaVersion",1,
                "occurredAt",event.getCreatedAt().toString(),"traceId",UUID.randomUUID().toString().replace("-",""),
                "payload",json.readTree(event.getPayload()));
            try {
                kafka.send(topic,event.getAggregateId(),json.writeValueAsString(envelope)).get(15,TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Notification delivery interrupted",interrupted);
            } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException failure) {
                throw new IllegalStateException("Notification event was not acknowledged",failure);
            }
            event.markSent();
            repository.save(event);
        }
    }
}
