/** A client UUID makes a repeated start request idempotent; time comes from the server. */
package com.rev.lms_backend.dto.request;

/** Immutable HTTP data; authentication and audit values are supplied by the service. */
public record AssessmentStartRequest(String requestId) {}
