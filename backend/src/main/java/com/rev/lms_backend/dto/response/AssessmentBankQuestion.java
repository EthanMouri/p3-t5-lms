/** Manager-only question-bank entry, including its answer key. */
package com.rev.lms_backend.dto.response;

/** Immutable HTTP data; authentication and audit values are supplied by the service. */
public record AssessmentBankQuestion(
        String id,
        String prompt,
        java.util.List<AssessmentOption> options,
        String correctOptionId) {}
