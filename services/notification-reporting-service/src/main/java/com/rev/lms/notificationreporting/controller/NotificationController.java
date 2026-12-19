package com.rev.lms.notificationreporting.controller;

import com.rev.lms.notificationreporting.dto.CreateNotificationRequest;
import com.rev.lms.notificationreporting.dto.NotificationResponse;
import com.rev.lms.notificationreporting.dto.SentNotificationResponse;
import com.rev.lms.notificationreporting.dto.UnreadCountResponse;
import com.rev.lms.notificationreporting.service.NotificationService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping({"/api/notifications", "/api/v1/notifications"})
public class NotificationController {
    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    public List<NotificationResponse> inbox(
            @RequestHeader(value = "X-User-Id", required = false) Integer userId) {
        return notifications.inbox(userId);
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse unreadCount(
            @RequestHeader(value = "X-User-Id", required = false) Integer userId) {
        return notifications.unreadCount(userId);
    }

    @PatchMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@PathVariable Integer id,
                         @RequestHeader(value = "X-User-Id", required = false) Integer userId) {
        notifications.markRead(id, userId);
    }

    @PatchMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllRead(@RequestHeader(value = "X-User-Id", required = false) Integer userId) {
        notifications.markAllRead(userId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SentNotificationResponse create(@Valid @RequestBody CreateNotificationRequest request,
                                           @RequestHeader(value = "X-User-Id", required = false) Integer userId,
                                           Authentication authentication) {
        requireUserId(userId);
        boolean admin = hasRole(authentication, "ROLE_ADMIN");
        boolean teacher = hasRole(authentication, "ROLE_TEACHER");
        return notifications.create(request, userId, admin, teacher);
    }

    @GetMapping("/sent")
    public List<SentNotificationResponse> sent(
            @RequestHeader(value = "X-User-Id", required = false) Integer userId) {
        return notifications.sent(userId);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id,
                       @RequestHeader(value = "X-User-Id", required = false) Integer userId,
                       Authentication authentication) {
        requireUserId(userId);
        notifications.delete(id, userId, hasRole(authentication, "ROLE_ADMIN"));
    }

    private static boolean hasRole(Authentication authentication, String role) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals(role));
    }

    private static void requireUserId(Integer userId) {
        if (userId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing X-User-Id");
    }
}
