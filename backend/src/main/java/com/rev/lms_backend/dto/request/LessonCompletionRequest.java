/** Changes only the currently signed-in person's private lesson completion. */
package com.rev.lms_backend.dto.request;

/** Immutable HTTP data; authentication and audit values are supplied by the service. */
public record LessonCompletionRequest(Boolean completed) {}
