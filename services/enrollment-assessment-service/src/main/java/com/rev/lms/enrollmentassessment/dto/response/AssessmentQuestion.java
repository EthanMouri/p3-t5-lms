/** Student-visible question; deliberately contains no answer key. */
package com.rev.lms.enrollmentassessment.dto.response;

/** Immutable HTTP data; authentication and audit values are supplied by the service. */
public record AssessmentQuestion(
        String id, String prompt, java.util.List<AssessmentOption> options) {}
