package com.rev.lms_backend.model;

import java.time.Instant;

import com.rev.lms_backend.enums.Audience;
import com.rev.lms_backend.enums.NotificationType;
import com.rev.lms_backend.enums.Roles;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "notifications", indexes = @Index(name = "idx_notifications_creator", columnList = "created_by"))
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

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    protected Notification() { }

    public Notification(String title, String message, NotificationType type, Audience audience, 
                        Integer createdBy){
        this.title = title;
        this.message = message;
        this.type = type;
        this.audience = audience;
        this.createdBy = createdBy;
    }

    public Integer getId(){
        return id;
    }

    public String getTitle(){
        return title;
    }

    public String getMessage(){
        return message;
    }

    public NotificationType getType(){
        return type;
    }

    public Audience getAudience(){
        return audience;
    }

    public Integer getTargetUserId(){
        return targetUserId;
    }

    public Integer getTargetClassId(){
        return targetClassId;
    }

    public Roles getTargetRole() {
        return targetRole == null ? null : Roles.valueOf(targetRole);
    }

    public Integer getCreatedBy(){
        return createdBy;
    }

    public Instant getCreatedAt(){
        return createdAt;
    }

    public void setTargetUserId(Integer targetUserId) { this.targetUserId = targetUserId; }
    public void setTargetClassId(Integer targetClassId) { this.targetClassId = targetClassId; }
    public void setTargetRole(String targetRole) { this.targetRole = targetRole; }
}
