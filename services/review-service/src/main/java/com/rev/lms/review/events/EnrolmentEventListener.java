package com.rev.lms.review.events;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class EnrolmentEventListener {
    private final EnrolmentEventProcessor processor;

    public EnrolmentEventListener(EnrolmentEventProcessor processor) {
        this.processor = processor;
    }

    @KafkaListener(
            topics = "${lms.review.kafka.enrolment-topic:lms.enrollment.events}",
            groupId = "${spring.kafka.consumer.group-id:review-service}",
            containerFactory = "reviewKafkaListenerContainerFactory")
    public void receive(ConsumerRecord<String, String> record) {
        processor.process(record.key(), record.value());
    }
}
