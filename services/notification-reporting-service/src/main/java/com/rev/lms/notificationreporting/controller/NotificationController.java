package com.rev.lms.notificationreporting.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.rev.lms.notificationreporting.dto.CreateNotificationRequest;
import com.rev.lms.notificationreporting.dto.NotificationResponse;
import com.rev.lms.notificationreporting.dto.SentNotificationResponse;
import com.rev.lms.notificationreporting.dto.UnreadCountResponse;
import com.rev.lms.notificationreporting.service.NotificationService;

import jakarta.validation.Valid;

@RestController
@RequestMapping({"/api/notifications", "/api/v1/notifications"})
public class NotificationController {
    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    public List<NotificationResponse> inbox(@AuthenticationPrincipal Jwt jwt) {
        return notifications.inbox(currentUserId(jwt));
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse unreadCount(@AuthenticationPrincipal Jwt jwt) {
        return notifications.unreadCount(currentUserId(jwt));
    }

    @PatchMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@PathVariable Integer id,
                         @AuthenticationPrincipal Jwt jwt) {
        notifications.markRead(id, currentUserId(jwt));
    }

    @PatchMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllRead(@AuthenticationPrincipal Jwt jwt) {
        notifications.markAllRead(currentUserId(jwt));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SentNotificationResponse create(@Valid @RequestBody CreateNotificationRequest request,
                                           @AuthenticationPrincipal Jwt jwt,
                                           Authentication authentication) {
        boolean admin = hasRole(authentication, "ROLE_ADMIN");
        boolean teacher = hasRole(authentication, "ROLE_TEACHER");
        return notifications.create(request, currentUserId(jwt), admin, teacher, jwt.getTokenValue());
    }

    @GetMapping("/sent")
    public List<SentNotificationResponse> sent(@AuthenticationPrincipal Jwt jwt) {
        return notifications.sent(currentUserId(jwt));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id,
                       @AuthenticationPrincipal Jwt jwt,
                       Authentication authentication) {
        notifications.delete(id, currentUserId(jwt), hasRole(authentication, "ROLE_ADMIN"));
    }

    private static boolean hasRole(Authentication authentication, String role) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals(role));
    }


    private static Integer currentUserId(Jwt jwt) {
    if (jwt == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
    try {
        return Integer.valueOf(jwt.getSubject());
    } catch (NumberFormatException e) {
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid token subject");
    }
}
}
