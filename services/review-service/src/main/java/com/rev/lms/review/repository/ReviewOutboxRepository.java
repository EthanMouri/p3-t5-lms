package com.rev.lms.review.repository;

import com.rev.lms.review.model.OutboxEvent;
import com.rev.lms.review.model.OutboxStatus;
import com.rev.lms.review.model.Review;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewOutboxRepository extends JpaRepository<OutboxEvent, String> {
    List<OutboxEvent> findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus status);

    default void recordReviewCreated(Review review) {
        String eventId = UUID.randomUUID().toString();
        OutboxEvent event = new OutboxEvent();
        event.setEventId(eventId);
        event.setAggregateType("COURSE");
        event.setAggregateId(Integer.toString(review.getClassId()));
        event.setEventType("ReviewCreated");
        event.setPayload("{\"learnerId\":" + review.getUserId()
                + ",\"courseId\":" + review.getClassId()
                + ",\"rating\":" + review.getRating() + "}");
        event.setStatus(OutboxStatus.NEW);
        event.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        save(event);
    }
}
