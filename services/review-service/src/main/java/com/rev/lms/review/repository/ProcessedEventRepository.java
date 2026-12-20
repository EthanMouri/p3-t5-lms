package com.rev.lms.review.repository;

import com.rev.lms.review.model.ProcessedEvent;
import com.rev.lms.review.model.ProcessedEventId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedEventRepository
        extends JpaRepository<ProcessedEvent, ProcessedEventId> {
}
