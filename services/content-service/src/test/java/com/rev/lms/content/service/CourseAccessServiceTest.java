package com.rev.lms.content.service;

import com.rev.lms.content.client.CourseServiceClient;
import com.rev.lms.content.client.CourseServiceClient.CourseDetails;
import com.rev.lms.content.client.EnrollmentServiceClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CourseAccessServiceTest {
    private static final int COURSE = 25;
    private static final int TEACHER = 8;
    private static final int STUDENT = 12;
    private static final String TOKEN = "test-signed-token";
    private CourseServiceClient courses;
    private EnrollmentServiceClient enrollments;
    private CourseAccessService access;

    @BeforeEach
    void setup() {
        courses = mock(CourseServiceClient.class);
        enrollments = mock(EnrollmentServiceClient.class);
        access = new CourseAccessService(courses, enrollments);
        when(courses.getCourse(COURSE, TOKEN)).thenReturn(course("PUBLISHED"));
    }

    @Test
    void unauthenticatedRequestsCannotQueryAnyService() {
        status(HttpStatus.UNAUTHORIZED, () -> access.requireReader(null, COURSE));
        verifyNoInteractions(courses, enrollments);
    }

    @Test
    void invalidSubjectCannotSelectAnAccount() {
        status(HttpStatus.UNAUTHORIZED, () -> access.requireReader(jwt("not-a-user", "ACTIVE", "ROLE_ADMIN"), COURSE));
        verifyNoInteractions(courses, enrollments);
    }

    @Test
    void explicitlyInactiveStatusCannotAccessContent() {
        status(HttpStatus.UNAUTHORIZED, () -> access.requireReader(jwt("8", "INACTIVE", "ROLE_TEACHER"), COURSE));
        verifyNoInteractions(courses, enrollments);
    }

    @Test
    void currentIdentityTokenWithoutStatusCanReadAndManageOwnCourse() {
        var auth = jwt("8", null, "ROLE_TEACHER");
        assertTrue(access.requireReader(auth, COURSE).canManage());
        assertEquals(TEACHER, access.requireManager(auth, COURSE).actorUserId());
        verifyNoInteractions(enrollments);
    }

    @Test
    void unknownAndConflictingRolesAreRejected() {
        status(HttpStatus.FORBIDDEN, () -> access.requireReader(jwt("8", "ACTIVE", "SCOPE_read"), COURSE));
        status(HttpStatus.FORBIDDEN, () -> access.requireReader(jwt("8", "ACTIVE", "ROLE_ADMIN", "ROLE_STUDENT"), COURSE));
        verifyNoInteractions(courses, enrollments);
    }

    @Test
    void ownerCanReadAndManageUsingNumericJwtSubject() {
        var auth = jwt("8", "ACTIVE", "ROLE_TEACHER");
        assertTrue(access.requireReader(auth, COURSE).canManage());
        var manager = access.requireManager(auth, COURSE);
        assertEquals(TEACHER, manager.actorUserId());
        assertEquals(COURSE, manager.courseId());
        assertEquals("PUBLISHED", manager.courseStatus());
        verifyNoInteractions(enrollments);
    }

    @Test
    void administratorCanManageAnyCourse() {
        var auth = jwt("99", "ACTIVE", "ROLE_ADMIN");
        assertTrue(access.requireReader(auth, COURSE).canManage());
        assertEquals(99, access.requireManager(auth, COURSE).actorUserId());
        verifyNoInteractions(enrollments);
    }

    @Test
    void nonOwnerTeacherCannotReadOrManage() {
        var auth = jwt("9", "ACTIVE", "ROLE_TEACHER");
        status(HttpStatus.FORBIDDEN, () -> access.requireReader(auth, COURSE));
        status(HttpStatus.FORBIDDEN, () -> access.requireManager(auth, COURSE));
        verifyNoInteractions(enrollments);
    }

    @Test
    void enrolledStudentCanReadAndRecordOnlyOwnProgress() {
        when(enrollments.hasEnrollment(COURSE, STUDENT, TOKEN)).thenReturn(true);
        var auth = jwt("12", "ACTIVE", "ROLE_STUDENT");
        assertFalse(access.requireReader(auth, COURSE).canManage());
        assertEquals(STUDENT, access.requireProgress(auth, COURSE).userId());
        verify(enrollments, times(2)).hasEnrollment(COURSE, STUDENT, TOKEN);
    }

    @Test
    void unenrolledStudentCannotReadOrRecordProgress() {
        var auth = jwt("12", "ACTIVE", "ROLE_STUDENT");
        status(HttpStatus.FORBIDDEN, () -> access.requireReader(auth, COURSE));
        status(HttpStatus.FORBIDDEN, () -> access.requireProgress(auth, COURSE));
    }

    @Test
    void draftAndArchivedCoursesAreNotReadableByStudents() {
        var auth = jwt("12", "ACTIVE", "ROLE_STUDENT");
        when(courses.getCourse(COURSE, TOKEN)).thenReturn(course("DRAFT"), course("ARCHIVED"));
        status(HttpStatus.FORBIDDEN, () -> access.requireReader(auth, COURSE));
        status(HttpStatus.FORBIDDEN, () -> access.requireProgress(auth, COURSE));
        verifyNoInteractions(enrollments);
    }

    @Test
    void rolesCannotInvokeWrongOperations() {
        status(HttpStatus.FORBIDDEN, () -> access.requireManager(jwt("12", "ACTIVE", "ROLE_STUDENT"), COURSE));
        status(HttpStatus.FORBIDDEN, () -> access.requireProgress(jwt("8", "ACTIVE", "ROLE_TEACHER"), COURSE));
        status(HttpStatus.FORBIDDEN, () -> access.requireProgress(jwt("99", "ACTIVE", "ROLE_ADMIN"), COURSE));
        verifyNoInteractions(courses, enrollments);
    }

    @Test
    void supportsRequirementRoleNamesAsAliases() {
        assertTrue(access.requireReader(jwt("8", "ACTIVE", "ROLE_TRAINER"), COURSE).canManage());
        when(enrollments.hasEnrollment(COURSE, STUDENT, TOKEN)).thenReturn(true);
        assertEquals(STUDENT, access.requireProgress(jwt("12", "ACTIVE", "ROLE_LEARNER"), COURSE).userId());
    }

    @Test
    void invalidCourseIdFailsBeforeNetworkCall() {
        status(HttpStatus.BAD_REQUEST, () -> access.requireReader(jwt("8", "ACTIVE", "ROLE_TEACHER"), 0));
        verifyNoInteractions(courses, enrollments);
    }

    @Test
    void unavailableCourseOrEnrollmentDoesNotGrantAccess() {
        var auth = jwt("12", "ACTIVE", "ROLE_STUDENT");
        when(courses.getCourse(COURSE, TOKEN)).thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));
        status(HttpStatus.SERVICE_UNAVAILABLE, () -> access.requireReader(auth, COURSE));
        verifyNoInteractions(enrollments);
        doReturn(course("PUBLISHED")).when(courses).getCourse(COURSE, TOKEN);
        when(enrollments.hasEnrollment(COURSE, STUDENT, TOKEN))
                .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));
        status(HttpStatus.SERVICE_UNAVAILABLE, () -> access.requireReader(auth, COURSE));
    }

    private static CourseDetails course(String status) {
        return new CourseDetails(COURSE, "Example course", TEACHER, status);
    }

    private static Authentication jwt(String subject, String status, String... authorities) {
        var builder = Jwt.withTokenValue(TOKEN).header("alg", "RS256").subject(subject)
                .claim("email", "viewer@example.invalid");
        if (status != null) builder.claim("status", status);
        return new JwtAuthenticationToken(builder.build(), Arrays.stream(authorities)
                .map(SimpleGrantedAuthority::new).toList(), "viewer@example.invalid");
    }

    private static void status(HttpStatus expected, Runnable operation) {
        assertEquals(expected, assertThrows(ResponseStatusException.class, operation::run).getStatusCode());
    }
}
