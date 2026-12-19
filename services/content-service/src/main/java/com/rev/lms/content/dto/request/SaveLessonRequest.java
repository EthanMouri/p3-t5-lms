/** Request for a version-checked edit, without browser-controlled audit fields. */
package com.rev.lms.content.dto.request;
import java.util.Map;
/** version is the value loaded by the editor; stale edits return a conflict. */
public record SaveLessonRequest(Map<String, Object> content, boolean publish, long version) {}
