package com.rev.lms_backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rev.lms_backend.dto.CourseResponse;
import com.rev.lms_backend.enums.Roles;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.ModuleSqlRepository;
import java.security.Principal;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.server.ResponseStatusException;

class AssessmentCatalogServiceTest {

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final CourseAccessService access = mock(CourseAccessService.class);
    private final ModuleSqlRepository modules = mock(ModuleSqlRepository.class);
    private final NotifPublisher notifications = mock(NotifPublisher.class);
    private final AssessmentCatalogService service =
            new AssessmentCatalogService(jdbc, access, modules, notifications);
    private final Principal principal = () -> "student@example.com";
    private final Users student = new Users();

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.reset(jdbc, access, modules, notifications);
        student.setUserId(31);
        student.setRoles(Roles.STUDENT);
        when(access.requireCurrent(principal)).thenReturn(student);
    }

    @Test
    void coursesMapsTeacherAndAvailabilityFromSqlRows() throws Exception {
        ResultSet row = mock(ResultSet.class);
        when(row.getInt(1)).thenReturn(2);
        when(row.getString(2)).thenReturn("Java");
        when(row.getString(3)).thenReturn("Course description");
        when(row.getString(4)).thenReturn("Technology");
        when(row.getString(5)).thenReturn("Ada");
        when(row.getString(6)).thenReturn("Lovelace");
        when(row.getInt(7)).thenReturn(12);
        when(row.getInt(8)).thenReturn(8);
        when(row.getObject(9, LocalDate.class)).thenReturn(LocalDate.now().minusDays(1));
        when(row.getObject(10, LocalDate.class)).thenReturn(LocalDate.now().minusDays(1));
        when(jdbc.query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<CourseResponse>>any()))
                .thenAnswer(invocation -> {
                    RowMapper<CourseResponse> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(row, 0));
                });

        List<CourseResponse> courses = service.courses();

        assertEquals(1, courses.size());
        assertEquals("Ada Lovelace", courses.getFirst().instructor());
        assertFalse(courses.getFirst().isActive());
        verify(row, org.mockito.Mockito.times(2)).getObject(10, LocalDate.class);
    }

    @Test
    void successfulEnrollmentWritesOnceAndNotifiesTheStudent() throws Exception {
        when(jdbc.queryForList(anyString(), eq(Integer.class), eq(4), eq(31)))
                .thenReturn(List.of());
        stubCourseDetails("Java", LocalDate.now().plusDays(1));

        service.enroll(principal, 4);

        verify(modules).lockCourse(4);
        verify(jdbc).update(
                "INSERT INTO student_classes(class_id,student_id) VALUES(?,?)", 4, 31);
        verify(notifications).notifyEnrolled(31, "Java");
    }

    @Test
    void existingEnrollmentIsIdempotent() {
        when(jdbc.queryForList(anyString(), eq(Integer.class), eq(4), eq(31)))
                .thenReturn(List.of(31));

        service.enroll(principal, 4);

        verify(jdbc, never()).update(anyString(), org.mockito.ArgumentMatchers.<Object[]>any());
        verify(notifications, never()).notifyEnrolled(eq(31), anyString());
    }

    @Test
    void onlyStudentsCanEnrollAndClosedCoursesAreRejected() throws Exception {
        Users teacher = new Users();
        teacher.setRoles(Roles.TEACHER);
        when(access.requireCurrent(principal)).thenReturn(teacher);
        var forbidden = assertThrows(ResponseStatusException.class,
                () -> service.enroll(principal, 4));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());

        when(access.requireCurrent(principal)).thenReturn(student);
        when(jdbc.queryForList(anyString(), eq(Integer.class), eq(4), eq(31)))
                .thenReturn(List.of());
        stubCourseDetails("Past course", LocalDate.now().minusDays(1));
        var closed = assertThrows(ResponseStatusException.class,
                () -> service.enroll(principal, 4));
        assertEquals(HttpStatus.CONFLICT, closed.getStatusCode());
        verify(notifications, never()).notifyEnrolled(anyInt(), anyString());
    }

    private void stubCourseDetails(String title, LocalDate endDate) throws Exception {
        ResultSet row = mock(ResultSet.class);
        when(row.getString(1)).thenReturn(title);
        when(row.getObject(2, LocalDate.class)).thenReturn(endDate);
        when(jdbc.query(anyString(),
                org.mockito.ArgumentMatchers.<RowMapper<Object[]>>any(), eq(4)))
                .thenAnswer(invocation -> {
                    RowMapper<Object[]> mapper = invocation.getArgument(1);
                    return Collections.singletonList(mapper.mapRow(row, 0));
                });
    }
}
