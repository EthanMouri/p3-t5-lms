package com.rev.lms_backend.dto;

import com.rev.lms_backend.model.NotifRecipient;
import com.rev.lms_backend.enums.NotificationType;

import java.time.Instant;

/** One item in a user's inbox. */
public record NotificationResponse(
        Integer id,
        String title,
        String message,
        NotificationType type,
        Instant createdAt,
        boolean read
) {
    public static NotificationResponse from(NotifRecipient r) {
        var n = r.getNotification();
        return new NotificationResponse(n.getId(), n.getTitle(), n.getMessage(), n.getType(), n.getCreatedAt(), r.isRead());
    }
}