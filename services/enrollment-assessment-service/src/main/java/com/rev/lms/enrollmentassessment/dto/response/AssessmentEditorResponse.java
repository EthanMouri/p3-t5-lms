/** Manager-only draft content; students never receive the bank or correct-option IDs. */
package com.rev.lms.enrollmentassessment.dto.response;

import java.util.List;

public record AssessmentEditorResponse(
        AssessmentSummary assessment,
        String moduleName,
        List<AssessmentBankQuestion> fixedQuestions,
        boolean bankEnabled,
        int bankDrawCount,
        List<AssessmentBankQuestion> bankQuestions,
        String publicationStatus,
        boolean hasPublished) {}
