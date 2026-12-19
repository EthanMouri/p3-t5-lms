package com.rev.lms.course.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Preserves Project 2's create request. Owner and audit fields are never accepted from a caller. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CourseRequest(
    @JsonAlias("className") @NotBlank @Size(max = 255) String title,
    @Size(max = 10000) String description,
    @JsonAlias("classCategory") @NotBlank @Size(max = 255) String category,
    @PositiveOrZero int lessonCount,
    @PositiveOrZero int durationHours,
    @NotNull LocalDate startDate,
    @NotNull LocalDate endDate,
    @Size(max = 50) String level
) {}
