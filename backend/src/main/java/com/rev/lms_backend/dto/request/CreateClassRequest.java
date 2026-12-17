/** Request for a new course/class; teacher, audit fields, and the id are set by the server. */
package com.rev.lms_backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateClassRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 10000) String description,
        @NotBlank @Size(max = 255) String category,
        @PositiveOrZero int lessonCount,
        @PositiveOrZero int durationHours,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate) {
}
