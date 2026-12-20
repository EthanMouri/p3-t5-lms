package com.rev.lms.review;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;
import com.rev.lms.authentication.AuthenticationVerificationController;
import com.rev.lms.authentication.ServletSecurityConfiguration;
import com.rev.lms.kafka.KafkaConnectionHealthConfiguration;

@SpringBootApplication
@EnableScheduling
@Import({ServletSecurityConfiguration.class, AuthenticationVerificationController.class, KafkaConnectionHealthConfiguration.class})
public class ReviewServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReviewServiceApplication.class, args);
    }
}
