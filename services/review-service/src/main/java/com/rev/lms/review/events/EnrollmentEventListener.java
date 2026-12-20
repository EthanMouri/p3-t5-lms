package com.rev.lms.review.events;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class EnrollmentEventListener {
    private final EnrollmentEventProcessor processor;

    public EnrollmentEventListener(EnrollmentEventProcessor processor) {
        this.processor = processor;
    }

    @KafkaListener(
            topics = "${lms.review.kafka.enrollment-topic:lms.enrollment.events}",
            groupId = "${spring.kafka.consumer.group-id:review-service}",
            containerFactory = "reviewKafkaListenerContainerFactory")
    public void receive(ConsumerRecord<String, String> record) {
        processor.process(record.key(), record.value());
    }
}
