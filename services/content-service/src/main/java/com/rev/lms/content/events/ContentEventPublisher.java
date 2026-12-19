package com.rev.lms.content.events;

import com.rev.lms.content.repository.ContentOutboxRepository.PendingEvent;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/** Sends a JSON envelope using the learner ID as the Kafka partition key. */
@Component
public class ContentEventPublisher {
    private final KafkaTemplate<String, String> kafka;
    private final String topic;

    public ContentEventPublisher(KafkaTemplate<String, String> kafka,
                                 @Value("${lms.content.kafka.content-topic:lms.content.events}") String topic) {
        this.kafka = kafka;
        this.topic = topic;
    }

    public void publish(PendingEvent event) {
        try {
            kafka.send(topic, event.learnerKey(), event.envelope()).get(15, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Kafka publication interrupted.", interrupted);
        } catch (ExecutionException | TimeoutException error) {
            // Mongo outbox row stays NEW. A later attempt may deliver the same event ID.
            throw new IllegalStateException("Kafka publication not acknowledged.", error);
        }
    }
}
