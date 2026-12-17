package com.rev.lms_backend.dto;

import com.rev.lms_backend.enums.Audience;
import com.rev.lms_backend.enums.NotificationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/v1/notifications. Set only the target that matches audienceType:
 * USER -> targetUserId, CLASS -> targetClassId, ROLE -> targetRole, ALL -> none.
 */
public record CreateNotifRequest(
        @NotBlank @Size(max = 150) String title,
        @NotBlank @Size(max = 2000) String message,
        @NotNull NotificationType type,
        @NotNull Audience audienceType,
        Integer targetUserId,
        Integer targetClassId,
        String targetRole
) { }
