/** Editable lesson snapshots returned only to an authorized teacher or admin. */
package com.rev.lms_backend.dto.response;
import java.util.Map;
/** The version prevents one editor from silently replacing another editor's changes. */
public record LessonEditorResponse(String id, String moduleId, int courseId, long version,
                                  Map<String, Object> draft, Map<String, Object> published, String moduleName) {
    /** Retains the original constructor for callers that do not display the module name. */
    public LessonEditorResponse(String id, String moduleId, int courseId, long version,
                                Map<String, Object> draft, Map<String, Object> published) {
        this(id, moduleId, courseId, version, draft, published, "");
    }
}
