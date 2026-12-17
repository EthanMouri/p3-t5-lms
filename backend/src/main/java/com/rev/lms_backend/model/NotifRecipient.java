package com.rev.lms_backend.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity 
@Table(
    name = "notification_recipients",
    uniqueConstraints = @UniqueConstraint(name = "uq_notification_recipient", columnNames = {"notification_id", "user_id"}),
    indexes = @Index(name = "idx_notification_recipients_user", columnList = "user_id")
)
public class NotifRecipient {
    @Id 
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "recipient_id")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "notification_id", nullable = false)
    private Notification notification;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(name = "read_at")
    private Instant readAt;

    protected NotifRecipient() { }

    public NotifRecipient(Notification notification, Integer userId) {
        this.notification = notification;
        this.userId = userId;
    }

    public Integer getId() { return id; }
    public Notification getNotification() { return notification; }
    public Integer getUserId() { return userId; }
    public Instant getReadAt() { return readAt; }
    public boolean isRead() { return readAt != null; }

    public void markRead() {
        if (readAt == null) readAt = Instant.now();
    }
}
