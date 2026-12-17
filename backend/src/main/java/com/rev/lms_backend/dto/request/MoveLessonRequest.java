/** Expected source and destination; targetIndex means before that row, or append when null. */
package com.rev.lms_backend.dto.request;
public record MoveLessonRequest(String sourceModuleId, String targetModuleId, Integer targetIndex) {}
