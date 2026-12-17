/** Current viewer metadata and only their own assessment attempt history. */
package com.rev.lms_backend.dto.response;

/** Immutable HTTP data; authentication and audit values are supplied by the service. */
public record AssessmentDetailResponse(
        AssessmentSummary assessment, java.util.List<AssessmentAttemptResponse> attempts) {}
