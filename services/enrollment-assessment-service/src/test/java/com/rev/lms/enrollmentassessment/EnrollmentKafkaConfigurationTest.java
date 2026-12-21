package com.rev.lms.enrollmentassessment;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ContainerProperties;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class EnrollmentKafkaConfigurationTest {
    @Test void configuresRecordAcknowledgementsForEventConsumers(){
        @SuppressWarnings("unchecked") ConsumerFactory<String,String> consumer=mock(ConsumerFactory.class);
        @SuppressWarnings("unchecked") KafkaTemplate<String,String> producer=mock(KafkaTemplate.class);
        var factory=new EnrollmentKafkaConfiguration().kafkaListenerContainerFactory(consumer,producer);
        assertEquals(ContainerProperties.AckMode.RECORD,factory.getContainerProperties().getAckMode());
    }
}
