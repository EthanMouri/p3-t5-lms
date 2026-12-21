/** An ordered content reference and its optional manager-visible publication status. */
package com.rev.lms.enrollmentassessment.dto.response;
import java.time.Instant;
/** Only the matching lesson/assessment ID is populated; names do not identify records. */
public record ModuleItemSummary(String id, String moduleId, String kind, String lessonId,
                                Integer assessmentId, int position, String title, String status,
                                Instant createdAt) {
    /** Keeps existing callers compatible when no creation timestamp is available. */
    public ModuleItemSummary(String id, String moduleId, String kind, String lessonId,
                             Integer assessmentId, int position, String title, String status) {
        this(id, moduleId, kind, lessonId, assessmentId, position, title, status, null);
    }
    /** Keeps existing callers compatible when no status is needed. */
    public ModuleItemSummary(String id, String moduleId, String kind, String lessonId,
                             Integer assessmentId, int position, String title) {
        this(id, moduleId, kind, lessonId, assessmentId, position, title, "", null);
    }
}
