/** Teacher/admin assessment roster for the course they are allowed to manage. */
package com.rev.lms.enrollmentassessment.dto.response;

/** Immutable HTTP data; authentication and audit values are supplied by the service. */
public record AssessmentRosterResponse(
        AssessmentSummary assessment, java.util.List<AssessmentRosterStudent> students) {}
