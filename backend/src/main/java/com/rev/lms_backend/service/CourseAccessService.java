/** Resolves real signed-in users and checks permission to read one course. */
package com.rev.lms_backend.service;

import com.rev.lms_backend.enums.Roles;
import com.rev.lms_backend.model.ClassModel;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.ClassRepository;
import com.rev.lms_backend.repository.UsersRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.security.Principal;
import java.util.Objects;

/** Applies course access rules before any lesson content is queried. */
@Service
public class CourseAccessService {
    private final UsersRepository users;
    private final ClassRepository courses;
    private final JdbcTemplate jdbc;

    /** Uses the existing user/course repositories and enrollment table. */
    public CourseAccessService(UsersRepository users, ClassRepository courses, JdbcTemplate jdbc) {
        this.users = users;
        this.courses = courses;
        this.jdbc = jdbc;
    }

    /** Allows enrolled students, the owning teacher, and admins; returns the course. */
    public ClassModel requireReader(Principal principal, int courseId) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to read this course.");
        }
        if (courseId < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Course ID must be positive.");
        }
        Users user = users.findByEmail(principal.getName()).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.UNAUTHORIZED, "The signed-in account no longer exists."));
        if (user.getUserId() == null || user.getRoles() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "The account is incomplete.");
        }
        ClassModel course = courses.findById(courseId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found."));
        if (user.getRoles() == Roles.ADMIN) return course;
        if (user.getRoles() == Roles.TEACHER && Objects.equals(course.getTeacherId(), user.getUserId())) {
            return course;
        }
        if (user.getRoles() == Roles.STUDENT) {
            Integer enrolled = jdbc.queryForObject(
                "SELECT COUNT(*) FROM student_classes WHERE class_id = ? AND student_id = ?",
                Integer.class, courseId, user.getUserId());
            if (enrolled != null && enrolled > 0) return course;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this course.");
    }
    /** Allows only the owning teacher or an admin and returns the real author account. */
    public Users requireManager(Principal principal, int courseId) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to edit this course.");
        }
        if (courseId < 1) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Course ID must be positive.");
        Users user = users.findByEmail(principal.getName()).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account not found."));
        ClassModel course = courses.findById(courseId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found."));
        if (user.getUserId() != null && (user.getRoles() == Roles.ADMIN ||
            user.getRoles() == Roles.TEACHER && Objects.equals(course.getTeacherId(), user.getUserId()))) return user;
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot edit this course.");
    }

    /** Reports management permission after a successful course read, using database roles. */
    public boolean canManage(Principal principal, int courseId) {
        if (principal == null) return false;
        Users user = users.findByEmail(principal.getName()).orElse(null);
        ClassModel course = courses.findById(courseId).orElse(null);
        return user != null && user.getUserId() != null && course != null &&
            (user.getRoles() == Roles.ADMIN || user.getRoles() == Roles.TEACHER && Objects.equals(course.getTeacherId(), user.getUserId()));
    }

    /** Returns the real account behind a JWT principal, never an identity supplied in request JSON. */
    public Users requireCurrent(Principal principal) {
        if(principal==null || principal.getName()==null || principal.getName().isBlank())
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Sign in to continue.");
        return users.findByEmail(principal.getName()).filter(user -> user.getUserId()!=null && user.getRoles()!=null)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,"The signed-in account no longer exists."));
    }
}
