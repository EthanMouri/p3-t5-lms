package com.rev.lms.content.events;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class CourseEventListener {
    private final CourseEventProcessor processor;

    public CourseEventListener(CourseEventProcessor processor) {
        this.processor = processor;
    }

    @KafkaListener(topics = "${lms.content.kafka.course-topic:lms.course.events}",
            groupId = "${spring.kafka.consumer.group-id:content-service}",
            containerFactory = "contentCourseEventsKafkaListenerContainerFactory")
    public void receive(ConsumerRecord<String, String> record) {
        processor.process(record.key(), record.value());
    }
}
