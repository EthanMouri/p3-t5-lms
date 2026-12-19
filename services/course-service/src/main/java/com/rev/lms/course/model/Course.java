package com.rev.lms.course.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** The existing classes table, including Project 3 lifecycle and audit columns. */
public record Course(int classId, String className, String classCategory, int teacherId,
                     String description, int lessonCount, int durationHours,
                     LocalDate startDate, LocalDate endDate, LocalDate createdAt, int createdBy,
                     LocalDate updatedAt, Integer modifiedBy, CourseStatus courseStatus,
                     String level, LocalDateTime publishedAt, String instructorDisplayName) {}
