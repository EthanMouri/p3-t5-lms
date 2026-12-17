/** Small manager-only listing data, without transferring rich lesson bodies. */
package com.rev.lms_backend.dto.response;
/** Status is Draft, Published, or Draft changes according to the stored snapshots. */
public record LessonListingSummary(String title, String status) {}
