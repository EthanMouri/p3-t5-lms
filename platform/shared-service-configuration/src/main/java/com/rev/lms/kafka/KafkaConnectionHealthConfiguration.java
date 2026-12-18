package com.rev.lms.kafka;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaAdmin;

@Configuration(proxyBeanMethods = false)
public class KafkaConnectionHealthConfiguration {
    @Bean
    HealthIndicator localKafka(KafkaAdmin kafkaAdmin) {
        kafkaAdmin.setOperationTimeout(5);
        return () -> {
            try {
                kafkaAdmin.describeTopics("lms.identity.events");
                return Health.up().build();
            } catch (Exception exception) {
                return Health.down().build();
            }
        };
    }
}
