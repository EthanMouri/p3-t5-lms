package com.rev.lms_backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rev.lms_backend.enums.Roles;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class JdbcRecipientDirectoryTest {

    private final JdbcTemplate jdbc = org.mockito.Mockito.mock(JdbcTemplate.class);
    private final JdbcRecipientDirectory directory = new JdbcRecipientDirectory(jdbc);

    @Test
    void recipientListsUseTheRequestedClassRoleAndAllUsersQueries() {
        when(jdbc.queryForList(
                        anyString(), eq(Integer.class), any(Object[].class)))
                .thenReturn(List.of(4, 5));

        assertEquals(List.of(4, 5), directory.studentsInClass(3));
        assertEquals(List.of(4, 5), directory.usersWithRole(Roles.STUDENT));
        verify(jdbc).queryForList(
                "SELECT student_id FROM student_classes WHERE class_id = ?",
                Integer.class,
                3);
        verify(jdbc).queryForList(
                "SELECT user_id FROM users WHERE roles = ?",
                Integer.class,
                "STUDENT");

        when(jdbc.queryForList("SELECT user_id FROM users", Integer.class))
                .thenReturn(List.of(4, 5));
        assertEquals(List.of(4, 5), directory.allUsers());
    }

    @Test
    void existenceAndMembershipChecksHandlePositiveZeroAndNullCounts() {
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class)))
                .thenReturn(1L, 0L, 1L, 0L, null);

        assertTrue(directory.userExists(4));
        assertFalse(directory.classExists(3));
        assertTrue(directory.isTeacherOfClass(8, 3));
        assertFalse(directory.isStudentOfTeacher(8, 4));
        assertFalse(directory.userExists(9));
    }
}
