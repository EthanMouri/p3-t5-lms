package com.rev.lms.notificationreporting.dto;

import com.rev.lms.notificationreporting.domain.NotificationRecipient;
import com.rev.lms.notificationreporting.domain.NotificationType;
import java.time.Instant;

public record NotificationResponse(
        Integer id,
        String title,
        String message,
        NotificationType type,
        Instant createdAt,
        boolean read
) {
    public static NotificationResponse from(NotificationRecipient recipient) {
        var notification = recipient.getNotification();
        return new NotificationResponse(notification.getId(), notification.getTitle(),
                notification.getMessage(), notification.getType(),
                notification.getCreatedAt(), recipient.isRead());
    }
}
