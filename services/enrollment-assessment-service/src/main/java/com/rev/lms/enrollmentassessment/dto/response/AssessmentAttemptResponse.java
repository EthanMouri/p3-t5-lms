/** Owned attempt state with a server deadline and no correct-answer key. */
package com.rev.lms.enrollmentassessment.dto.response;

/** Immutable HTTP data; authentication and audit values are supplied by the service. */
public record AssessmentAttemptResponse(
        String attemptId,
        int assessmentId,
        int courseId,
        String moduleId,
        String title,
        String description,
        String status,
        java.time.Instant startedAt,
        java.time.Instant deadlineAt,
        java.time.Instant submittedAt,
        java.time.Instant serverNow,
        long revision,
        java.util.List<AssessmentQuestion> questions,
        java.util.Map<String, String> answers,
        Integer earnedPoints,
        int totalPoints,
        String feedback,
        int attemptsRemaining) {}
