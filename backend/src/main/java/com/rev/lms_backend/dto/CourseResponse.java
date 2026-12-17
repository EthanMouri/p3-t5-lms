package com.rev.lms_backend.dto;

import java.time.LocalDate;
import java.util.List;

public record CourseResponse(
        Integer id,
        String title,
        String description,
        String category,
        String instructor,
        int lessons,
        int durationHours,
        boolean isActive,
        LocalDate startDate,
        LocalDate endDate,
        List<String> theme) {
}
