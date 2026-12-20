package com.rev.lms.identity.controller;

import com.rev.lms.identity.model.User;
import com.rev.lms.identity.repository.UserRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
public class UserDirectoryController {
    private final UserRepository users;
    public UserDirectoryController(UserRepository users) { this.users = users; }

    public record DirectoryEntry(Integer userId, String firstName, String lastName, String role) {
        static DirectoryEntry from(User user) {
            return new DirectoryEntry(user.getUserId(), user.getFirstName(), user.getLastName(), user.getRole().name());
        }
    }

    @GetMapping("/api/auth/directory")
    @PreAuthorize("isAuthenticated()")
    public List<DirectoryEntry> displayNames(@RequestParam List<Integer> ids) {
        if (ids.size() > 500) throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "At most 500 user IDs per request");
        return users.findAllById(ids).stream().map(DirectoryEntry::from).toList();
    }

    @GetMapping("/api/v1/admin/users/directory")
    @PreAuthorize("hasRole('ADMIN')")
    public List<DirectoryEntry> directory() {
        return users.findAll().stream().map(DirectoryEntry::from).toList();
    }
}
