/** Assessment completion and feedback for one enrolled student; no lesson progress. */
package com.rev.lms.enrollmentassessment.dto.response;

/** Immutable HTTP data; authentication and audit values are supplied by the service. */
public record AssessmentRosterStudent(
        int id,
        String name,
        String email,
        boolean completed,
        boolean inProgress,
        int attemptsRemaining,
        java.util.List<AssessmentAttemptResponse> attempts) {}
