/** Moves an existing assessment reference within its current course. */
package com.rev.lms.enrollmentassessment.dto.request;

/** Immutable HTTP data; authentication and audit values are supplied by the service. */
public record AssessmentMoveRequest(
        String sourceModuleId, String targetModuleId, Integer targetIndex) {}
