package com.rev.lms.notificationreporting.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "notifications")
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "notification_id")
    private Integer id;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 2000)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private NotificationType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "audience_type", nullable = false, length = 10)
    private Audience audience;

    @Column(name = "target_user_id")
    private Integer targetUserId;
    @Column(name = "target_class_id")
    private Integer targetClassId;
    @Column(name = "target_role", length = 10)
    private String targetRole;
    @Column(name = "created_by")
    private Integer createdBy;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "source_event_id", length = 100)
    private String sourceEventId;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }

    protected Notification() {}

    public Notification(String title, String message, NotificationType type, Audience audience, Integer createdBy) {
        this.title = title;
        this.message = message;
        this.type = type;
        this.audience = audience;
        this.createdBy = createdBy;
    }

    public Integer getId() { return id; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public NotificationType getType() { return type; }
    public Audience getAudience() { return audience; }
    public Integer getTargetUserId() { return targetUserId; }
    public Integer getTargetClassId() { return targetClassId; }
    public String getTargetRole() { return targetRole; }
    public Integer getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public String getSourceEventId() { return sourceEventId; }
    public void setTargetUserId(Integer targetUserId) { this.targetUserId = targetUserId; }
    public void setTargetClassId(Integer targetClassId) { this.targetClassId = targetClassId; }
    public void setTargetRole(String targetRole) { this.targetRole = targetRole; }
    public void setSourceEventId(String sourceEventId) { this.sourceEventId = sourceEventId; }
}
