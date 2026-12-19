package com.rev.lms.course.security;

import java.util.HashSet;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

public record CourseActor(int userId, Role role, String bearer) {
    public enum Role { ADMIN, TEACHER, STUDENT }
    public static CourseActor from(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken jwt) || !jwt.isAuthenticated()) {
            throw unauthorized();
        }
        int id;
        try {
            id = Integer.parseInt(jwt.getToken().getSubject());
            if (id <= 0) throw new NumberFormatException();
        } catch (NumberFormatException invalid) {
            throw unauthorized();
        }
        // Identity's current signed JWT omits status. Explicit non-active status is denied.
        String status = jwt.getToken().getClaimAsString("status");
        if (status != null && !"ACTIVE".equals(status)) throw unauthorized();
        Set<Role> roles = new HashSet<>();
        for (var authority : jwt.getAuthorities()) {
            switch (authority.getAuthority()) {
                case "ROLE_ADMIN" -> roles.add(Role.ADMIN);
                case "ROLE_TEACHER", "ROLE_TRAINER" -> roles.add(Role.TEACHER);
                case "ROLE_STUDENT", "ROLE_LEARNER" -> roles.add(Role.STUDENT);
                default -> { }
            }
        }
        if (roles.size() != 1) throw forbidden();
        return new CourseActor(id, roles.iterator().next(), jwt.getToken().getTokenValue());
    }

    @Override
    public String toString() {
        return "CourseActor[userId=" + userId + ", role=" + role + "]";
    }

    public void requireManager() {
        if (role == Role.STUDENT) throw forbidden();
    }
    public boolean manages(int owner) {
        return role == Role.ADMIN || (role == Role.TEACHER && userId == owner);
    }
    public void requireOwner(int owner) {
        if (!manages(owner)) throw forbidden();
    }
    public static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot access or manage this course.");
    }
    private static ResponseStatusException unauthorized() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in with an active account.");
    }
}
