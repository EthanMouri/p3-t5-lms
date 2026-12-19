package com.rev.lms.notificationreporting.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "processed_events")
@IdClass(ProcessedEventKey.class)
public class ProcessedEvent {
    @Id
    @Column(name = "event_id", length = 100)
    private String eventId;
    @Id
    @Column(name = "consumer_name", length = 100)
    private String consumerName;
    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    @PrePersist
    void onCreate() {
        if (processedAt == null) processedAt = Instant.now();
    }

    protected ProcessedEvent() {}

    public ProcessedEvent(String eventId, String consumerName) {
        this.eventId = eventId;
        this.consumerName = consumerName;
    }
}
