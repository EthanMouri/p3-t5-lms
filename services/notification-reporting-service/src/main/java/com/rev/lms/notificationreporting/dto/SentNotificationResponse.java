package com.rev.lms.notificationreporting.dto;

import com.rev.lms.notificationreporting.domain.Audience;
import com.rev.lms.notificationreporting.domain.Notification;
import com.rev.lms.notificationreporting.domain.NotificationType;
import java.time.Instant;

public record SentNotificationResponse(
        Integer id,
        String title,
        String message,
        NotificationType type,
        Audience audienceType,
        Integer targetUserId,
        Integer targetClassId,
        String targetRole,
        Instant createdAt,
        long recipientCount,
        long readCount
) {
    public static SentNotificationResponse from(Notification notification, long recipientCount, long readCount) {
        return new SentNotificationResponse(notification.getId(), notification.getTitle(), notification.getMessage(),
                notification.getType(), notification.getAudience(), notification.getTargetUserId(),
                notification.getTargetClassId(), notification.getTargetRole(), notification.getCreatedAt(),
                recipientCount, readCount);
    }
}
