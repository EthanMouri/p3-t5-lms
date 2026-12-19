package com.rev.lms.course.dto;

import com.rev.lms.course.model.Course;
import java.util.List;

/** Zero-based page, with an exact count independent of the page size. */
public record CoursePage(List<Course> content, int number, int size, long totalElements, long totalPages) {
    public static CoursePage of(List<Course> courses, int page, int size, long count) {
        return new CoursePage(courses, page, size, count, (count + size - 1) / size);
    }
}
