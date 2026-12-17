/** One answer choice with a stable UUID. */
package com.rev.lms_backend.dto.response;

/** Immutable HTTP data; authentication and audit values are supplied by the service. */
public record AssessmentOption(String id, String label) {}
