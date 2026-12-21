package com.rev.lms.review.auth;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReviewAccessServiceTest {
    private final ReviewAccessService service = new ReviewAccessService();

    @Test
    void mapsIdentityServiceStudentClaimToLearnerActor() {
        JwtAuthenticationToken learner = authentication(
                "42", "learner@example.test", "ROLE_STUDENT");

        ReviewAccessService.ReviewActor actor = service.requireLearner(learner);

        assertEquals(42, actor.userId());
        assertEquals("learner@example.test", actor.email());
        assertEquals(ReviewAccessService.Role.LEARNER, actor.role());
    }

    @Test
    void rejectsInvalidSubjectsAndTokensWithoutAnLmsRole() {
        assertEquals(401, assertThrows(ResponseStatusException.class,
                () -> service.authenticate(authentication("not-a-number", "user@example.test", "ROLE_STUDENT")))
                .getStatusCode().value());
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> service.authenticate(authentication("42", "user@example.test", "SCOPE_read")))
                .getStatusCode().value());
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> service.requireLearner(authentication("42", "trainer@example.test", "ROLE_TEACHER")))
                .getStatusCode().value());
    }

    @Test
    void requiresTheReviewOwnerOrAnAdministrator() {
        JwtAuthenticationToken learner = authentication("42", "learner@example.test", "ROLE_STUDENT");
        JwtAuthenticationToken admin = authentication("99", "admin@example.test", "ROLE_ADMIN");

        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> service.requireOwnerOrAdmin(learner, 7)).getStatusCode().value());
        assertEquals(42, service.requireOwnerOrAdmin(learner, 42).userId());
        assertEquals(99, service.requireOwnerOrAdmin(admin, 7).userId());
    }

    @Test
    void requiresAuthenticatedPositiveSubjectAndExactlyOneRole() {
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> service.authenticate(null)).getStatusCode().value());
        var token = authentication("42", "user@example.test", "ROLE_STUDENT");
        token.setAuthenticated(false);
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> service.authenticate(token)).getStatusCode().value());
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> service.authenticate(authentication("0","user@example.test","ROLE_STUDENT"))).getStatusCode().value());
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> service.authenticate(authentication("42"," ","ROLE_STUDENT"))).getStatusCode().value());
        Jwt missingEmail = Jwt.withTokenValue("token").header("alg","RS256").subject("42").build();
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> service.authenticate(new JwtAuthenticationToken(missingEmail,List.of(new SimpleGrantedAuthority("ROLE_STUDENT"))))).getStatusCode().value());
        var multiple = new JwtAuthenticationToken(token.getToken(), List.of(new SimpleGrantedAuthority("ROLE_STUDENT"),new SimpleGrantedAuthority("ROLE_ADMIN")));
        assertEquals(403, assertThrows(ResponseStatusException.class, () -> service.authenticate(multiple)).getStatusCode().value());
        assertEquals(403, assertThrows(ResponseStatusException.class, () -> service.requireAdmin(authentication("42","user@example.test","ROLE_STUDENT"))).getStatusCode().value());
        assertEquals(ReviewAccessService.Role.TRAINER, service.authenticate(authentication("42","user@example.test","ROLE_TRAINER")).role());
        assertEquals(ReviewAccessService.Role.LEARNER, service.authenticate(authentication("42","user@example.test","ROLE_LEARNER")).role());
    }

    private static JwtAuthenticationToken authentication(String subject, String email, String authority) {
        Jwt token = Jwt.withTokenValue("validated-token")
                .header("alg", "RS256")
                .subject(subject)
                .claim("email", email)
                .build();
        return new JwtAuthenticationToken(token, List.of(new SimpleGrantedAuthority(authority)));
    }
}