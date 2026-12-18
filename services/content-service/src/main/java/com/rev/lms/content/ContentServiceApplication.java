package com.rev.lms.content;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import com.rev.lms.authentication.ServletSecurityConfiguration;
import com.rev.lms.authentication.AuthenticationVerificationController;
import com.rev.lms.kafka.KafkaConnectionHealthConfiguration;

@SpringBootApplication
@Import({ServletSecurityConfiguration.class, AuthenticationVerificationController.class, KafkaConnectionHealthConfiguration.class})
public class ContentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ContentServiceApplication.class, args);
    }
}
