/**
 * Preserves the teammate's real course catalog and enrollment behavior under shared terminology.
 */
package com.rev.lms_backend.service;

import com.rev.lms_backend.dto.CourseResponse;
import com.rev.lms_backend.enums.Roles;
import com.rev.lms_backend.repository.ModuleSqlRepository;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;

@Service
public class AssessmentCatalogService {
    private final JdbcTemplate jdbc;
    private final CourseAccessService access;
    private final ModuleSqlRepository modules;
    private final NotifPublisher notifications;

    public AssessmentCatalogService(
            JdbcTemplate jdbc,
            CourseAccessService access,
            ModuleSqlRepository modules,
            NotifPublisher notifications) {
        this.jdbc = jdbc;
        this.access = access;
        this.modules = modules;
        this.notifications = notifications;
    }

    /** Uses the existing CourseResponse shape consumed by course cards and enrollment screens. */
    public List<CourseResponse> courses() {
        return jdbc.query(
                "SELECT"
                    + " c.class_id,c.`class`,c.description,c.class_category,u.first_name,u.lastname,c.lesson_count,c.duration_hours,c.start_date,c.end_date"
                    + " FROM classes c JOIN users u ON u.user_id=c.teacher_id ORDER BY c.class_id",
                (r, i) ->
                        new CourseResponse(
                                r.getInt(1),
                                r.getString(2),
                                r.getString(3),
                                r.getString(4),
                                r.getString(5) + " " + r.getString(6),
                                r.getInt(7),
                                r.getInt(8),
                                !r.getObject(10, LocalDate.class).isBefore(LocalDate.now()),
                                r.getObject(9, LocalDate.class),
                                r.getObject(10, LocalDate.class),
                                List.of("#0369a1", "#164e63")));
    }

    /** Enrollment and its system notification share the same SQL transaction. */
    @Transactional
    public void enroll(Principal principal, int course) {
        var user = access.requireCurrent(principal);
        if (user.getRoles() != Roles.STUDENT)
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Use a student account to enroll.");
        modules.lockCourse(course);
        if (!jdbc.queryForList(
                        "SELECT 1 FROM student_classes WHERE class_id=? AND student_id=?",
                        Integer.class,
                        course,
                        user.getUserId())
                .isEmpty()) return;
        var dates =
                jdbc.query(
                                "SELECT `class`,end_date FROM classes WHERE class_id=?",
                                (r, i) ->
                                        new Object[] {
                                            r.getString(1), r.getObject(2, LocalDate.class)
                                        },
                                course)
                        .getFirst();
        if (((LocalDate) dates[1]).isBefore(LocalDate.now()))
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "This course is closed for enrollment.");
        jdbc.update(
                "INSERT INTO student_classes(class_id,student_id) VALUES(?,?)",
                course,
                user.getUserId());
        notifications.notifyEnrolled(user.getUserId(), (String) dates[0]);
    }
}
