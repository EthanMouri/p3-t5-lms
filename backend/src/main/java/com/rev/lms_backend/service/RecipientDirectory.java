package com.rev.lms_backend.service;

import java.util.List;

import com.rev.lms_backend.enums.Roles;

/**
 * Answers who should receive a notification (students in a class, users with a role, ...).
 * Currently implemented with read-only SQL in JdbcRecipientDirectory.
 */
public interface RecipientDirectory {

    List<Integer> studentsInClass(Integer classId);

    List<Integer> usersWithRole(Roles role);

    List<Integer> allUsers();

    boolean userExists(Integer userId);

    boolean classExists(Integer classId);

    boolean isTeacherOfClass(Integer teacherId, Integer classId);

    /** True if the student is enrolled in at least one class this teacher teaches. */
    boolean isStudentOfTeacher(Integer teacherId, Integer studentId);
}
