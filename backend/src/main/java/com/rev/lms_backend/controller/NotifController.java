package com.rev.lms_backend.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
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

import com.rev.lms_backend.dto.CreateNotifRequest;
import com.rev.lms_backend.dto.NotificationResponse;
import com.rev.lms_backend.dto.SentNotifResponse;
import com.rev.lms_backend.dto.UnreadCountResponse;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.UsersRepository;
import com.rev.lms_backend.service.NotifService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("api/notifications")
public class NotifController {
    private final NotifService notifService;
    private final UsersRepository users;

    public NotifController(NotifService notifService, UsersRepository users){
        this.notifService = notifService;
        this.users = users;
    }

    private Users currentUser(Authentication auth){
        if(auth == null){
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not logged in");
        }
        return users.findByEmail(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }
    @GetMapping
    public List<NotificationResponse> inbox(Authentication auth){
        return notifService.inbox(currentUser(auth));
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse unreadCount(Authentication auth){
        return new UnreadCountResponse(notifService.unreadCount(currentUser(auth)));
    }

    @PatchMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@PathVariable Integer id, Authentication auth){
        notifService.markRead(id, currentUser(auth));
    }

    @PatchMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllRead(Authentication auth){
        notifService.markAllRead(currentUser(auth));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SentNotifResponse create(@Valid @RequestBody CreateNotifRequest request, Authentication auth){
        return notifService.create(request, currentUser(auth));
    }

    @GetMapping("/sent")
    public List<SentNotifResponse> sent(Authentication auth){
        return notifService.sent(currentUser(auth));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id, Authentication auth){
        notifService.delete(id, currentUser(auth));
    }

}
