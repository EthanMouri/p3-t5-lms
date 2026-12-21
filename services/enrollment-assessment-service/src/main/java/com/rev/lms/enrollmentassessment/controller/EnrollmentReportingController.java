package com.rev.lms.enrollmentassessment.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class EnrollmentReportingController {
    private final JdbcTemplate jdbc;
    public EnrollmentReportingController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping("/assessments/count")
    public long assessmentCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM assessments WHERE deleted_at IS NULL", Long.class);
    }
    @GetMapping("/enrollments/count")
    public long enrollmentCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM student_classes WHERE enrollment_status IN ('CONFIRMED','COMPLETED')", Long.class);
    }
}
