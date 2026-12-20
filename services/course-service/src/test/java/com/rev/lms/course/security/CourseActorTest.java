package com.rev.lms.course.security;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

class CourseActorTest {
    @Test
    void acceptsCurrentIdentityClaimsAndRoleAliases() {
        var teacher = CourseActor.from(jwt("8", null, "TEACHER"));
        assertEquals(8, teacher.userId());
        assertEquals("signed-token", teacher.bearer());
        assertFalse(teacher.toString().contains("signed-token"));
        assertEquals(CourseActor.Role.TEACHER, teacher.role());
        assertTrue(teacher.manages(8));
        assertFalse(teacher.manages(9));
        teacher.requireManager();
        teacher.requireOwner(8);
        status(HttpStatus.FORBIDDEN, () -> teacher.requireOwner(9));
        assertTrue(CourseActor.from(jwt("99", "ACTIVE", "ADMIN")).manages(8));
        assertEquals(CourseActor.Role.TEACHER, CourseActor.from(jwt("8", "ACTIVE", "TRAINER")).role());
        var student = CourseActor.from(jwt("12", "ACTIVE", "STUDENT"));
        assertFalse(student.manages(12));
        status(HttpStatus.FORBIDDEN, student::requireManager);
        assertEquals(CourseActor.Role.STUDENT, CourseActor.from(jwt("12", null, "LEARNER")).role());
        assertEquals(CourseActor.Role.TEACHER, CourseActor.from(jwt("8", null, "TEACHER", "TRAINER", "OTHER")).role());
    }

    @Test
    void rejectsInvalidAuthenticationRoleAndStatus() {
        status(HttpStatus.UNAUTHORIZED, () -> CourseActor.from(null));
        status(HttpStatus.UNAUTHORIZED, () -> CourseActor.from(new UsernamePasswordAuthenticationToken("email", "pass")));
        var unauthenticated = jwt("8", null, "TEACHER");
        unauthenticated.setAuthenticated(false);
        status(HttpStatus.UNAUTHORIZED, () -> CourseActor.from(unauthenticated));
        status(HttpStatus.UNAUTHORIZED, () -> CourseActor.from(jwt("not-numeric", null, "TEACHER")));
        status(HttpStatus.UNAUTHORIZED, () -> CourseActor.from(jwt("0", null, "TEACHER")));
        status(HttpStatus.UNAUTHORIZED, () -> CourseActor.from(jwt("8", "INACTIVE", "TEACHER")));
        status(HttpStatus.FORBIDDEN, () -> CourseActor.from(jwt("8", null, "OTHER")));
        status(HttpStatus.FORBIDDEN, () -> CourseActor.from(jwt("8", null, "TEACHER", "STUDENT")));
    }

    private static JwtAuthenticationToken jwt(String subject, String status, String... roles) {
        var builder = Jwt.withTokenValue("signed-token").header("alg", "RS256").subject(subject).claim("email", "test@example.invalid");
        if (status != null) builder.claim("status", status);
        return new JwtAuthenticationToken(builder.build(), Arrays.stream(roles)
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList());
    }

    private static void status(HttpStatus expected, Runnable operation) {
        assertEquals(expected, assertThrows(ResponseStatusException.class, operation::run).getStatusCode());
    }
}
