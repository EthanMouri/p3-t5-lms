package com.rev.lms.notificationreporting.dto;

import com.rev.lms.notificationreporting.domain.Audience;
import com.rev.lms.notificationreporting.domain.NotificationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateNotificationRequest(
        @NotBlank @Size(max = 150) String title,
        @NotBlank @Size(max = 2000) String message,
        @NotNull NotificationType type,
        @NotNull Audience audienceType,
        Integer targetUserId,
        Integer targetClassId,
        String targetRole
) {}
