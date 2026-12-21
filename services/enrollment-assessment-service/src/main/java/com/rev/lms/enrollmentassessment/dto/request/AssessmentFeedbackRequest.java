/** Manager feedback for a submitted attempt belonging to the requested assessment. */
package com.rev.lms.enrollmentassessment.dto.request;

/** Immutable HTTP data; authentication and audit values are supplied by the service. */
public record AssessmentFeedbackRequest(int studentId, String attemptId, String feedback) {}
