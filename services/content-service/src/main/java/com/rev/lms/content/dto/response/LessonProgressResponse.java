package com.rev.lms.content.dto.response;

/** Versioned Project 3 response; the legacy endpoint still returns just completed. */
public record LessonProgressResponse(String lessonId, int courseId, boolean completed, String status,
                                     int completedLessons, int totalLessons, boolean courseCompleted) {}
