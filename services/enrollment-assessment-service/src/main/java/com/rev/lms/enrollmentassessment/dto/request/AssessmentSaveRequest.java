/** Editable draft configuration. Publication and server audit fields are managed separately. */
package com.rev.lms.enrollmentassessment.dto.request;

import java.time.Instant;
import java.util.List;

public record AssessmentSaveRequest(
        String title,
        String description,
        Instant startAt,
        Instant dueAt,
        Integer timeLimitMinutes,
        Integer maxAttempts,
        List<AssessmentQuestionInput> fixedQuestions,
        Boolean bankEnabled,
        Integer bankDrawCount,
        List<AssessmentQuestionInput> bankQuestions,
        Boolean publish,
        Long version) {}
