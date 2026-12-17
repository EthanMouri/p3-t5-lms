/** Checks real account roles, teacher ownership, and enrollment before reads. */
package com.rev.lms_backend.service;
import com.rev.lms_backend.enums.Roles;
import com.rev.lms_backend.model.ClassModel;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.ClassRepository;
import com.rev.lms_backend.repository.UsersRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.security.Principal;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CourseAccessServiceTest {
    UsersRepository users;
    ClassRepository courses;
    JdbcTemplate jdbc;
    CourseAccessService access;
    Users user;
    ClassModel course;
    Principal principal = () -> "reader@example.com";

    @BeforeEach void setup() {
        users = mock(UsersRepository.class); courses = mock(ClassRepository.class); jdbc = mock(JdbcTemplate.class);
        access = new CourseAccessService(users, courses, jdbc);
        user = new Users(); user.setUserId(2); user.setRoles(Roles.STUDENT);
        course = new ClassModel(); course.setClassId(9); course.setClassName("Java"); course.setTeacherId(1);
        when(users.findByEmail(principal.getName())).thenReturn(Optional.of(user));
        when(courses.findById(9)).thenReturn(Optional.of(course));
    }
    @Test void rejectsMissingPrincipalBeforeQueries() {
        assertStatus(HttpStatus.UNAUTHORIZED, () -> access.requireReader(null, 9));
        verifyNoInteractions(users, courses, jdbc);
    }
    @Test void rejectsInvalidCourseId() {
        assertStatus(HttpStatus.BAD_REQUEST, () -> access.requireReader(principal, 0));
        verifyNoInteractions(users, courses, jdbc);
    }
    @Test void rejectsDeletedAccount() {
        when(users.findByEmail(principal.getName())).thenReturn(Optional.empty());
        assertStatus(HttpStatus.UNAUTHORIZED, () -> access.requireReader(principal, 9));
        verifyNoInteractions(courses, jdbc);
    }
    @Test void reportsMissingCourse() {
        when(courses.findById(9)).thenReturn(Optional.empty());
        assertStatus(HttpStatus.NOT_FOUND, () -> access.requireReader(principal, 9));
    }
    @Test void allowsAdminWithoutEnrollment() {
        user.setRoles(Roles.ADMIN);
        assertSame(course, access.requireReader(principal, 9)); verifyNoInteractions(jdbc);
    }
    @Test void allowsOwningTeacherWithoutEnrollment() {
        user.setUserId(1); user.setRoles(Roles.TEACHER);
        assertSame(course, access.requireReader(principal, 9)); verifyNoInteractions(jdbc);
    }
    @Test void rejectsOtherTeacher() {
        user.setRoles(Roles.TEACHER);
        assertStatus(HttpStatus.FORBIDDEN, () -> access.requireReader(principal, 9)); verifyNoInteractions(jdbc);
    }
    @Test void allowsEnrolledStudentUsingDatabaseUserId() {
        when(jdbc.queryForObject("SELECT COUNT(*) FROM student_classes WHERE class_id = ? AND student_id = ?",
            Integer.class, 9, 2)).thenReturn(1);
        assertSame(course, access.requireReader(principal, 9));
    }
    @Test void rejectsUnenrolledStudent() {
        when(jdbc.queryForObject("SELECT COUNT(*) FROM student_classes WHERE class_id = ? AND student_id = ?",
            Integer.class, 9, 2)).thenReturn(0);
        assertStatus(HttpStatus.FORBIDDEN, () -> access.requireReader(principal, 9));
    }
    @Test void rejectsEnrollmentRowsWithNoCountAndAccountsWithoutIds() {
        when(jdbc.queryForObject("SELECT COUNT(*) FROM student_classes WHERE class_id = ? AND student_id = ?",
            Integer.class, 9, 2)).thenReturn(null);
        assertStatus(HttpStatus.FORBIDDEN, () -> access.requireReader(principal, 9));

        user.setUserId(null);
        assertStatus(HttpStatus.UNAUTHORIZED, () -> access.requireReader(principal, 9));
        assertStatus(HttpStatus.FORBIDDEN, () -> access.requireManager(principal, 9));
    }
    @Test void rejectsIncompleteAccount() {
        user.setRoles(null);
        assertStatus(HttpStatus.UNAUTHORIZED, () -> access.requireReader(principal, 9)); verifyNoInteractions(courses, jdbc);
    }
    private void assertStatus(HttpStatus status, org.junit.jupiter.api.function.Executable operation) {
        assertEquals(status, assertThrows(ResponseStatusException.class, operation).getStatusCode());
    }
    @Test void enrolledStudentCannotUseManagementMethods() {
        assertStatus(HttpStatus.FORBIDDEN,()->access.requireManager(principal,9));
    }
    @Test void owningTeacherCanManageAndSuppliesRealUserId() {
        user.setRoles(Roles.TEACHER);user.setUserId(1);
        assertEquals(1,access.requireManager(principal,9).getUserId());assertTrue(access.canManage(principal,9));
    }
    @Test void otherTeacherCannotManage() {
        user.setRoles(Roles.TEACHER);assertStatus(HttpStatus.FORBIDDEN,()->access.requireManager(principal,9));assertFalse(access.canManage(principal,9));
    }

    @Test void adminCanManageAnotherTeachersCourse() {
        user.setRoles(Roles.ADMIN);
        assertSame(user,access.requireManager(principal,9));assertTrue(access.canManage(principal,9));
    }

    @Test void nullAndBlankPrincipalNamesAreRejectedBeforeDatabaseReads() {
        assertStatus(HttpStatus.UNAUTHORIZED, () -> access.requireReader(() -> null, 9));
        assertStatus(HttpStatus.UNAUTHORIZED, () -> access.requireReader(() -> " ", 9));
        assertStatus(HttpStatus.UNAUTHORIZED, () -> access.requireManager(null, 9));
        assertStatus(HttpStatus.UNAUTHORIZED, () -> access.requireManager(() -> null, 9));
        assertStatus(HttpStatus.UNAUTHORIZED, () -> access.requireCurrent(() -> " "));
        assertStatus(HttpStatus.UNAUTHORIZED, () -> access.requireManager(() -> " ", 9));
        assertStatus(HttpStatus.UNAUTHORIZED, () -> access.requireCurrent(() -> null));
        verifyNoInteractions(users, courses, jdbc);
    }

    @Test void managerLookupRejectsInvalidCourseAndMissingAccountOrCourse() {
        assertStatus(HttpStatus.BAD_REQUEST, () -> access.requireManager(principal, 0));
        when(users.findByEmail(principal.getName())).thenReturn(Optional.empty());
        assertStatus(HttpStatus.UNAUTHORIZED, () -> access.requireManager(principal, 9));

        when(users.findByEmail(principal.getName())).thenReturn(Optional.of(user));
        when(courses.findById(9)).thenReturn(Optional.empty());
        assertStatus(HttpStatus.NOT_FOUND, () -> access.requireManager(principal, 9));
    }

    @Test void canManageReturnsFalseForMissingIdentityAndCourse() {
        assertFalse(access.canManage(null, 9));
        when(users.findByEmail(principal.getName())).thenReturn(Optional.empty());
        assertFalse(access.canManage(principal, 9));

        when(users.findByEmail(principal.getName())).thenReturn(Optional.of(user));
        when(courses.findById(9)).thenReturn(Optional.empty());
        assertFalse(access.canManage(principal, 9));

        when(courses.findById(9)).thenReturn(Optional.of(course));
        user.setUserId(null);
        assertFalse(access.canManage(principal, 9));

        user.setUserId(2);
        user.setRoles(null);
        assertFalse(access.canManage(principal, 9));
    }

    @Test void requireCurrentRejectsDeletedAndIncompleteAccounts() {
        when(users.findByEmail(principal.getName())).thenReturn(Optional.empty());
        assertStatus(HttpStatus.UNAUTHORIZED, () -> access.requireCurrent(principal));

        user.setUserId(null);
        when(users.findByEmail(principal.getName())).thenReturn(Optional.of(user));
        assertStatus(HttpStatus.UNAUTHORIZED, () -> access.requireCurrent(principal));

        user.setUserId(2);
        user.setRoles(null);
        assertStatus(HttpStatus.UNAUTHORIZED, () -> access.requireCurrent(principal));
    }

    @Test void requireCurrentReturnsACompleteAccount() {
        assertSame(user, access.requireCurrent(principal));
    }
}
