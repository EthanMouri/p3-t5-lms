package com.rev.lms.content.dto.response;

import java.util.List;

/** Course completion is derived, not a second independently stored completion flag. */
public record CourseProgressResponse(int courseId, int completedLessons, int totalLessons,
                                     boolean courseCompleted, List<String> completedLessonIds) {
    public CourseProgressResponse {
        completedLessonIds = List.copyOf(completedLessonIds);
    }
}
