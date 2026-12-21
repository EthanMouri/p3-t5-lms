/** A question owned by this assessment, including its manager-only correct choice. */
package com.rev.lms.enrollmentassessment.dto.request;

import java.util.List;

public record AssessmentQuestionInput(
        String id, String prompt, List<AssessmentOptionInput> options, String correctOptionId) {}
