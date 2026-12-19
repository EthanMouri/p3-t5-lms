package com.rev.lms.review.events;

import com.rev.lms.review.model.OutboxEvent;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class ReviewEventPublisher {
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final String topic;

    public ReviewEventPublisher(KafkaTemplate<String, String> kafkaTemplate,
                                @Value("${lms.review.kafka.review-topic:lms.review.events}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    public void publish(OutboxEvent event) {
        String traceId = MDC.get("traceId");
        if (traceId == null || !traceId.matches("[a-fA-F0-9]{32}")) {
            traceId = java.util.UUID.randomUUID().toString().replace("-", "");
        }
        String occurredAt = event.getCreatedAt().atOffset(java.time.ZoneOffset.UTC).toInstant().toString();
        String envelope = "{\"eventId\":\"" + event.getEventId()
                + "\",\"eventType\":\"" + event.getEventType()
                + "\",\"schemaVersion\":1"
                + ",\"occurredAt\":\"" + occurredAt
                + "\",\"traceId\":\"" + traceId
                + "\",\"payload\":" + event.getPayload() + "}";
        try {
            kafkaTemplate.send(topic, event.getAggregateId(), envelope)
                    .get(15, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Kafka publication interrupted.", interrupted);
        } catch (ExecutionException | TimeoutException error) {
            throw new IllegalStateException("Kafka publication not acknowledged.", error);
        }
    }
}
