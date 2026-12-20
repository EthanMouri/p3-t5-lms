package com.rev.lms.course.dto;

import java.time.LocalDate;
import java.util.List;
import com.rev.lms.course.model.Course;
import com.rev.lms.course.model.CourseStatus;

/** Original React API field names, with additive lifecycle/owner information. */
public record CourseResponse(int id, String title, String description, String category,
                             String instructor, int lessons, int durationHours,
                             boolean isActive, LocalDate startDate, LocalDate endDate,
                             List<String> theme, int teacherId, CourseStatus courseStatus) {
    public static CourseResponse from(Course course, String instructor) {
        String displayName = instructor != null ? instructor : course.instructorDisplayName();
        if (displayName == null) displayName = "Instructor #" + course.teacherId();
        return new CourseResponse(course.classId(), course.className(), course.description(),
                course.classCategory(), displayName, course.lessonCount(), course.durationHours(),
                course.courseStatus() == CourseStatus.PUBLISHED && !course.endDate().isBefore(LocalDate.now()),
                course.startDate(), course.endDate(), List.of("#0369a1", "#164e63"),
                course.teacherId(), course.courseStatus());
    }
}
