package com.rev.lms.review.auth;

import java.util.EnumSet;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReviewAccessService {
    public enum Role {
        ADMIN,
        TRAINER,
        LEARNER
    }

    public record ReviewActor(int userId, String email, Role role) {}

    public ReviewActor authenticate(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken jwt) || !jwt.isAuthenticated()) {
            throw unauthorized();
        }

        int userId;
        try {
            userId = Integer.parseInt(jwt.getToken().getSubject());
            if (userId < 1) throw new NumberFormatException();
        } catch (NumberFormatException exception) {
            throw unauthorized();
        }

        String email = jwt.getToken().getClaimAsString("email");
        if (email == null || email.isBlank()) throw unauthorized();

        Set<Role> roles = EnumSet.noneOf(Role.class);
        for (GrantedAuthority authority : jwt.getAuthorities()) {
            Role role = mapRole(authority.getAuthority());
            if (role != null) roles.add(role);
        }
        if (roles.size() != 1) throw forbidden("The account must have exactly one valid LMS role.");

        return new ReviewActor(userId, email, roles.iterator().next());
    }

    public ReviewActor requireLearner(Authentication authentication) {
        ReviewActor actor = authenticate(authentication);
        if (actor.role() != Role.LEARNER) {
            throw forbidden("Only learners can submit reviews.");
        }
        return actor;
    }

    public ReviewActor requireAdmin(Authentication authentication) {
        ReviewActor actor = authenticate(authentication);
        if (actor.role() != Role.ADMIN) {
            throw forbidden("Only administrators can moderate reviews.");
        }
        return actor;
    }

    public ReviewActor requireOwnerOrAdmin(Authentication authentication, Integer reviewOwnerId) {
        ReviewActor actor = authenticate(authentication);
        if (!Integer.valueOf(actor.userId()).equals(reviewOwnerId) && actor.role() != Role.ADMIN) {
            throw forbidden("You can only manage your own review.");
        }
        return actor;
    }

    private Role mapRole(String authority) {
        return switch (authority) {
            case "ROLE_ADMIN" -> Role.ADMIN;
            case "ROLE_TEACHER", "ROLE_TRAINER" -> Role.TRAINER;
            case "ROLE_STUDENT", "ROLE_LEARNER" -> Role.LEARNER;
            default -> null;
        };
    }

    private ResponseStatusException unauthorized() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                "A valid identity-service token is required.");
    }

    private ResponseStatusException forbidden(String reason) {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, reason);
    }
}