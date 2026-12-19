package com.rev.lms.course.dto;

import com.rev.lms.course.model.Course;
import com.rev.lms.course.model.CourseStatus;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CourseResponseTest {
    @Test
    void prefersLiveNameThenStoredDisplaySnapshotThenIdAndKeepsLegacyActiveState() {
        assertEquals("Current Name", CourseResponse.from(course(CourseStatus.PUBLISHED, "Original Name", 1), "Current Name").instructor());
        assertEquals("Original Name", CourseResponse.from(course(CourseStatus.PUBLISHED, "Original Name", 1), null).instructor());
        assertEquals("Instructor #8", CourseResponse.from(course(CourseStatus.DRAFT, null, 1), null).instructor());
        assertTrue(CourseResponse.from(course(CourseStatus.PUBLISHED, null, 1), null).isActive());
        assertFalse(CourseResponse.from(course(CourseStatus.DRAFT, null, 1), null).isActive());
        assertFalse(CourseResponse.from(course(CourseStatus.ARCHIVED, null, 1), null).isActive());
        assertFalse(CourseResponse.from(course(CourseStatus.PUBLISHED, null, -1), null).isActive());
    }

    private static Course course(CourseStatus status, String name, int daysUntilEnd) {
        LocalDate today = LocalDate.now();
        return new Course(25, "Example", "Category", 8, "description", 2, 1,
                today.minusDays(2), today.plusDays(daysUntilEnd), today, 8,
                null, null, status, null, null, name);
    }
}
