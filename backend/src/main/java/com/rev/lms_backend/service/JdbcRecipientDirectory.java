package com.rev.lms_backend.service;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import com.rev.lms_backend.enums.Roles;

/**
 * TEMPORARY: read-only queries against the shared schema in SQL/LMS_DB.sql
 * (users, classes, student_classes). This avoids touching other modules' repositories,
 * which the HLD forbids. Replace with calls to their services once they exist.
 */
@Component
public class JdbcRecipientDirectory implements RecipientDirectory {

    private final JdbcTemplate jdbc;

    public JdbcRecipientDirectory(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Integer> studentsInClass(Integer classId) {
        return jdbc.queryForList("SELECT student_id FROM student_classes WHERE class_id = ?", Integer.class, classId);
    }

    @Override
    public List<Integer> usersWithRole(Roles role) {
        return jdbc.queryForList("SELECT user_id FROM users WHERE roles = ?", Integer.class, role.name());
    }

    @Override
    public List<Integer> allUsers() {
        return jdbc.queryForList("SELECT user_id FROM users", Integer.class);
    }

    @Override
    public boolean userExists(Integer userId) {
        return count("SELECT COUNT(*) FROM users WHERE user_id = ?", userId) > 0;
    }

    @Override
    public boolean classExists(Integer classId) {
        return count("SELECT COUNT(*) FROM classes WHERE class_id = ?", classId) > 0;
    }

    @Override
    public boolean isTeacherOfClass(Integer teacherId, Integer classId) {
        return count("SELECT COUNT(*) FROM classes WHERE class_id = ? AND teacher_id = ?", classId, teacherId) > 0;
    }

    @Override
    public boolean isStudentOfTeacher(Integer teacherId, Integer studentId) {
        return count("""
                SELECT COUNT(*) FROM student_classes sc
                JOIN classes c ON c.class_id = sc.class_id
                WHERE c.teacher_id = ? AND sc.student_id = ?
                """, teacherId, studentId) > 0;
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }
}
