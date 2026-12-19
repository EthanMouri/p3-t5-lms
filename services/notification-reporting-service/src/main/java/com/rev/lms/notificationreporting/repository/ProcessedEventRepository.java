package com.rev.lms.notificationreporting.repository;

import com.rev.lms.notificationreporting.domain.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, com.rev.lms.notificationreporting.domain.ProcessedEventKey> {
    boolean existsByEventIdAndConsumerName(String eventId, String consumerName);
}
