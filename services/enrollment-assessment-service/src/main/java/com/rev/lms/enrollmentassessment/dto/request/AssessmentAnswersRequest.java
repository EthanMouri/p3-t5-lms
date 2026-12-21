/** Saved choices plus a revision to reject stale browser writes. */
package com.rev.lms.enrollmentassessment.dto.request;

/** Immutable HTTP data; authentication and audit values are supplied by the service. */
public record AssessmentAnswersRequest(java.util.Map<String, String> answers, long revision) {}
