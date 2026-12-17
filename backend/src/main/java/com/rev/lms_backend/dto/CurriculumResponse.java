package com.rev.lms_backend.dto;

import java.util.List;

public record CurriculumResponse(
        Integer id,
        String title,
        String description,
        String category,
        String level,
        List<Integer> courseIds,
        List<String> theme) {
}
