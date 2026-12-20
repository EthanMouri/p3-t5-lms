package com.rev.lms.course.events;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component
public class CourseCommandListener {
    private final EnrollmentCourseValidator validator;
    public CourseCommandListener(EnrollmentCourseValidator validator) { this.validator = validator; }

    @KafkaListener(topics = "${lms.course.kafka.commands-topic:lms.saga.enrollment.commands}",
            containerFactory = "courseCommandKafkaListenerContainerFactory")
    public void receive(@Header(KafkaHeaders.RECEIVED_KEY) String key, String message) {
        validator.validate(key, message);
    }
}
