package com.rev.lms.content.service;

import com.rev.lms.content.client.CourseServiceClient;
import com.rev.lms.content.client.CourseServiceClient.CourseDetails;
import com.rev.lms.content.client.EnrollmentServiceClient;
import com.rev.lms.content.service.ContentOrganizationService.CourseContext;

import java.util.HashSet;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Central course authorization. Only Spring Security's validated JWT determines
 * the actor's ID and role. Course ownership and student enrollment are verified
 * with the services that actually own those records.
 */
@Service
public class CourseAccessService {
    public record ReaderAccess(CourseDetails course, int userId, boolean canManage) {}

    private enum Role { ADMIN, TEACHER, STUDENT }

    // Contains the signed token only internally; never return it in API responses.
    private static final class Actor {
        private final int userId;
        private final Role role;
        private final String bearer;
        private Actor(int userId, Role role, String bearer) {
            this.userId = userId;
            this.role = role;
            this.bearer = bearer;
        }
    }

    private final CourseServiceClient courses;
    private final EnrollmentServiceClient enrollments;

    public CourseAccessService(CourseServiceClient courses, EnrollmentServiceClient enrollments) {
        this.courses = courses;
        this.enrollments = enrollments;
    }

    /** Read published content as an enrolled student, course owner, or administrator. */
    public ReaderAccess requireReader(Authentication authentication, int courseId) {
        Actor actor = authenticate(authentication);
        CourseDetails course = checkedCourse(courseId, actor);
        if (manages(actor, course)) return new ReaderAccess(course, actor.userId, true);
        if (actor.role == Role.STUDENT) {
            requireEnrolled(actor, course);
            return new ReaderAccess(course, actor.userId, false);
        }
        throw forbidden("You do not have access to this course.");
    }

    /** Only the owner or an administrator may enter the editor or change organization. */
    public CourseContext requireManager(Authentication authentication, int courseId) {
        Actor actor = authenticate(authentication);
        if (actor.role == Role.STUDENT) throw forbidden("You cannot edit this course.");
        CourseDetails course = checkedCourse(courseId, actor);
        if (!manages(actor, course)) throw forbidden("You cannot edit this course.");
        return new CourseContext(course.classId(), course.courseStatus(), actor.userId);
    }

    /** New Project 3 progress operation: only the signed-in enrolled student. */
    public ReaderAccess requireProgress(Authentication authentication, int courseId) {
        Actor actor = authenticate(authentication);
        if (actor.role != Role.STUDENT) throw forbidden("Only enrolled students can record progress.");
        CourseDetails course = checkedCourse(courseId, actor);
        requireEnrolled(actor, course);
        return new ReaderAccess(course, actor.userId, false);
    }

    private void requireEnrolled(Actor actor, CourseDetails course) {
        // Do not allow learners into drafts or archived courses.
        if (!"PUBLISHED".equals(course.courseStatus())
                || !enrollments.hasEnrollment(course.classId(), actor.userId, actor.bearer)) {
            throw forbidden("You do not have access to this course.");
        }
    }

    private CourseDetails checkedCourse(int courseId, Actor actor) {
        if (courseId < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Course ID must be positive.");
        }
        return courses.getCourse(courseId, actor.bearer);
    }

    private boolean manages(Actor actor, CourseDetails course) {
        return actor.role == Role.ADMIN
                || actor.role == Role.TEACHER && course.teacherId() == actor.userId;
    }

    private Actor authenticate(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken jwt) || !jwt.isAuthenticated()) {
            throw unauthorized();
        }
        int userId;
        try {
            // The Project 3 token contract uses the stable numeric user ID as sub.
            userId = Integer.parseInt(jwt.getToken().getSubject());
            if (userId < 1) throw new NumberFormatException();
        } catch (NumberFormatException error) {
            throw unauthorized();
        }
        // The current Identity Service signs tokens without a status claim.
        // The shared resource server still validates signature, issuer, audience and expiry.
        // Identity owns account-status enforcement; an explicit non-active claim is denied.
        String status = jwt.getToken().getClaimAsString("status");
        if (status != null && !"ACTIVE".equals(status)) {
            throw unauthorized();
        }

        Set<Role> roles = new HashSet<>();
        for (GrantedAuthority authority : jwt.getAuthorities()) {
            switch (authority.getAuthority()) {
                case "ROLE_ADMIN" -> roles.add(Role.ADMIN);
                case "ROLE_TEACHER", "ROLE_TRAINER" -> roles.add(Role.TEACHER);
                case "ROLE_STUDENT", "ROLE_LEARNER" -> roles.add(Role.STUDENT);
                default -> { /* unrelated OAuth scopes cannot grant an LMS role */ }
            }
        }
        // The identity database has one LMS role per user.
        if (roles.size() != 1) throw forbidden("The account has no valid LMS role.");
        return new Actor(userId, roles.iterator().next(), jwt.getToken().getTokenValue());
    }

    private ResponseStatusException unauthorized() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in with an active account.");
    }

    private ResponseStatusException forbidden(String reason) {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, reason);
    }
}
