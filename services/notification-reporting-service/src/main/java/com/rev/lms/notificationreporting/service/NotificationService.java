package com.rev.lms.notificationreporting.service;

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
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NotificationService {
    private final NotificationRepository notifications;
    private final NotificationRecipientRepository recipients;
    private final OutboxEventRepository outbox;

    public NotificationService(NotificationRepository notifications,
                               NotificationRecipientRepository recipients,
                               OutboxEventRepository outbox) {
        this.notifications = notifications;
        this.recipients = recipients;
        this.outbox = outbox;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> inbox(Integer userId) {
        requireUserId(userId);
        return recipients.findInbox(userId).stream().map(NotificationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UnreadCountResponse unreadCount(Integer userId) {
        requireUserId(userId);
        return new UnreadCountResponse(recipients.countByUserIdAndReadAtIsNull(userId));
    }

    @Transactional
    public void markRead(Integer notificationId, Integer userId) {
        requireUserId(userId);
        NotificationRecipient recipient = recipients
                .findByNotificationIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        recipient.markRead();
        outbox.save(new OutboxEvent("Notification", notificationId.toString(), "NotificationRead",
                "{\"notificationId\":" + notificationId + ",\"recipientId\":" + userId + "}"));
    }

    @Transactional
    public int markAllRead(Integer userId) {
        requireUserId(userId);
        return recipients.markAllRead(userId, Instant.now());
    }

    @Transactional
    public SentNotificationResponse create(CreateNotificationRequest request, Integer creatorId,
                                          boolean admin, boolean teacher) {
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
                notification.setTargetUserId(request.targetUserId());
                yield List.of(request.targetUserId());
            }
            case CLASS -> {
                if (request.targetClassId() == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "targetClassId is required");
                }
                notification.setTargetClassId(request.targetClassId());
                yield List.of();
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
                yield List.of();
            }
            case ALL -> {
                if (!admin) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins can notify everyone");
                yield List.of();
            }
        };

        if (request.audienceType() != Audience.USER && recipientIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Recipient resolution requires a local audience projection");
        }
        notifications.save(notification);
        recipients.saveAll(recipientIds.stream()
                .distinct()
                .map(userId -> new NotificationRecipient(notification, userId))
                .toList());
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
        requireUserId(creatorId);
        return notifications.findByCreatedByOrderByCreatedAtDesc(creatorId).stream()
                .map(notification -> SentNotificationResponse.from(notification,
                        recipients.countByNotificationId(notification.getId()),
                        recipients.countByNotificationIdAndReadAtIsNull(notification.getId())))
                .toList();
    }

    @Transactional
    public void delete(Integer notificationId, Integer userId, boolean admin) {
        requireUserId(userId);
        Notification notification = notifications.findById(notificationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        if (!admin && !userId.equals(notification.getCreatedBy())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot delete this notification");
        }
        recipients.deleteByNotificationId(notificationId);
        notifications.delete(notification);
    }

    private static void requireUserId(Integer userId) {
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing X-User-Id");
        }
    }
}
