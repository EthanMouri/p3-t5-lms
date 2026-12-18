package com.rev.lms.enrollmentassessment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import com.rev.lms.authentication.ServletSecurityConfiguration;
import com.rev.lms.authentication.AuthenticationVerificationController;
import com.rev.lms.kafka.KafkaConnectionHealthConfiguration;

@SpringBootApplication
@Import({ServletSecurityConfiguration.class, AuthenticationVerificationController.class, KafkaConnectionHealthConfiguration.class})
public class EnrollmentAssessmentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(EnrollmentAssessmentServiceApplication.class, args);
    }
}
