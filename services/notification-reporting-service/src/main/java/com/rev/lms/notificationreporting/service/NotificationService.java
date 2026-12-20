package com.rev.lms.notificationreporting.service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.rev.lms.notificationreporting.domain.Audience;
import com.rev.lms.notificationreporting.domain.Notification;
import com.rev.lms.notificationreporting.domain.NotificationRecipient;
import com.rev.lms.notificationreporting.domain.NotificationType;
import com.rev.lms.notificationreporting.domain.OutboxEvent;
import com.rev.lms.notificationreporting.dto.CreateNotificationRequest;
import com.rev.lms.notificationreporting.dto.NotificationResponse;
import com.rev.lms.notificationreporting.dto.SentNotificationResponse;
import com.rev.lms.notificationreporting.dto.UnreadCountResponse;
import com.rev.lms.notificationreporting.repository.NotificationRecipientRepository;
import com.rev.lms.notificationreporting.repository.NotificationRepository;
import com.rev.lms.notificationreporting.repository.OutboxEventRepository;

@Service
public class NotificationService {
    private final NotificationRepository notifications;
    private final NotificationRecipientRepository recipients;
    private final OutboxEventRepository outbox;
    private final com.rev.lms.notificationreporting.repository.NotificationAudienceRepository audiences;
    private final NotificationDirectoryClient directory;

    public NotificationService(NotificationRepository notifications,
                               NotificationRecipientRepository recipients,
                               OutboxEventRepository outbox, com.rev.lms.notificationreporting.repository.NotificationAudienceRepository audiences, NotificationDirectoryClient directory) {
        this.notifications = notifications;
        this.recipients = recipients;
        this.outbox = outbox;
        this.audiences = audiences;
        this.directory = directory;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> inbox(Integer userId) {
        return recipients.findInbox(userId).stream().map(NotificationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UnreadCountResponse unreadCount(Integer userId) {
        return new UnreadCountResponse(recipients.countByUserIdAndReadAtIsNull(userId));
    }

    @Transactional
    public void markRead(Integer notificationId, Integer userId) {
        NotificationRecipient recipient = recipients
                .findByNotificationIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        if (recipient.isRead()) return;
        recipient.markRead();
        recipients.save(recipient);
        var event = new OutboxEvent("Notification", notificationId.toString(), "NotificationRead",
                "{\"notificationId\":" + notificationId + ",\"recipientId\":" + userId + "}");
        outbox.save(event);
        audiences.recordActivity(event.getId().toString(),"NotificationRead",event.getCreatedAt(),notificationId.toString(),userId);
    }

    @Transactional
    public int markAllRead(Integer userId) {
        var unread = recipients.findByUserIdAndReadAtIsNull(userId);
        unread.forEach(recipient -> markRead(recipient.getNotification().getId(),userId));
        return unread.size();
    }

    @Transactional
    public SentNotificationResponse create(CreateNotificationRequest request, Integer creatorId,
                                          boolean admin, boolean teacher, String token) {
        if (!admin && !teacher) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only teachers and admins can send notifications");
        }
        if (request.type() == NotificationType.ASSESSMENT_SCORE || request.type() == NotificationType.ENROLLMENT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "System notification types cannot be created manually");
        }

        Notification notification = new Notification(request.title().trim(), request.message().trim(),
                request.type(), request.audienceType(), creatorId);
        List<Integer> recipientIds = switch (request.audienceType()) {
            case USER -> {
                if (request.targetUserId() == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "targetUserId is required");
                }
                if (!directory.exists(request.targetUserId(),token))
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Recipient not found");
                if (!admin && directory.manageableCourses(token).stream()
                        .filter(course -> course.teacherId()==creatorId)
                        .noneMatch(course -> audiences.members(course.classId()).contains(request.targetUserId())))
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Recipient is not enrolled in a course you teach");
                notification.setTargetUserId(request.targetUserId());
                yield List.of(request.targetUserId());
            }
            case CLASS -> {
                if (request.targetClassId() == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "targetClassId is required");
                }
                notification.setTargetClassId(request.targetClassId());
                var course = directory.course(request.targetClassId(),token);
                if (!admin && course.teacherId()!=creatorId)
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN,"You do not teach this course");
                yield audiences.members(request.targetClassId());
            }
            case ROLE -> {
                if (!admin) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins can notify a role");
                if (request.targetRole() == null || request.targetRole().isBlank()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "targetRole is required");
                }
                String role;
                try {
                    role = request.targetRole().trim().toUpperCase(Locale.ROOT);
                    if (!List.of("STUDENT", "TEACHER", "ADMIN").contains(role)) throw new IllegalArgumentException();
                } catch (IllegalArgumentException exception) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown role");
                }
                notification.setTargetRole(role);
                yield directory.people(token).stream().filter(person -> role.equals(person.role())).map(NotificationDirectoryClient.Person::userId).toList();
            }
            case ALL -> {
                if (!admin) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins can notify everyone");
                yield directory.people(token).stream().map(NotificationDirectoryClient.Person::userId).toList();
            }
        };
        recipientIds = recipientIds.stream().distinct().toList();
        notifications.save(notification);
        recipients.saveAll(recipientIds.stream()
                .distinct()
                .map(userId -> new NotificationRecipient(notification, userId))
                .toList());
        if (notification.getId() != null) audiences.recordActivity(java.util.UUID.randomUUID().toString(),
                "NotificationCreated",Instant.now(),notification.getId().toString(),creatorId);
        return SentNotificationResponse.from(notification, recipientIds.size(), 0);
    }

    @Transactional
    public void createSystemNotification(Integer recipientId, NotificationType type,
                                         String title, String body, String sourceEventId) {
        if (sourceEventId != null && notifications.existsBySourceEventId(sourceEventId)) return;
        Notification notification = new Notification(title, body, type, Audience.USER, null);
        notification.setTargetUserId(recipientId);
        notification.setSourceEventId(sourceEventId);
        notifications.save(notification);
        recipients.save(new NotificationRecipient(notification, recipientId));
    }

    @Transactional(readOnly = true)
    public List<SentNotificationResponse> sent(Integer creatorId) {
        return notifications.findByCreatedByOrderByCreatedAtDesc(creatorId).stream()
                .map(notification -> SentNotificationResponse.from(notification,
                        recipients.countByNotificationId(notification.getId()),
                        recipients.countByNotificationIdAndReadAtIsNotNull(notification.getId())))
                .toList();
    }

    @Transactional
    public void delete(Integer notificationId, Integer userId, boolean admin) {
        Notification notification = notifications.findById(notificationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        if (!admin && !userId.equals(notification.getCreatedBy())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot delete this notification");
        }
        recipients.deleteByNotificationId(notificationId);
        notifications.delete(notification);
        audiences.recordActivity(java.util.UUID.randomUUID().toString(),"NotificationDeleted",Instant.now(),notificationId.toString(),userId);
    }
}
