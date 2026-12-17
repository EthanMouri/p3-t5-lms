/** A score represented by its earned and possible points. */
package com.rev.lms_backend.dto.response;

/** Immutable HTTP data; authentication and audit values are supplied by the service. */
public record AssessmentScore(int earnedPoints, int totalPoints) {}
