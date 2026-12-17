package com.rev.lms_backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.rev.lms_backend.dto.ReviewDTO;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

class ReviewDtoContractTest {

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Test
    void reviewPayloadSerializesAndDeserializesItsFullApiContract() throws Exception {
        ReviewDTO dto = new ReviewDTO(
                7,
                12,
                "Algebra",
                "Jordan Teacher",
                5,
                4,
                5,
                3,
                "Clear and useful",
                8,
                1,
                "Morgan Student",
                LocalDate.of(2026, 1, 2),
                LocalDate.of(2026, 1, 3),
                "LIKE");

        JsonNode payload = mapper.valueToTree(dto);
        assertEquals(7, payload.get("userId").intValue());
        assertEquals(12, payload.get("classId").intValue());
        assertEquals("Algebra", payload.get("className").textValue());
        assertEquals("Jordan Teacher", payload.get("instructorName").textValue());
        assertEquals(5, payload.get("rating").intValue());
        assertEquals(4, payload.get("teacherScore").intValue());
        assertEquals(5, payload.get("contentScore").intValue());
        assertEquals(3, payload.get("pacingScore").intValue());
        assertEquals("Clear and useful", payload.get("reviewText").textValue());
        assertEquals(8, payload.get("likes").intValue());
        assertEquals(1, payload.get("dislikes").intValue());
        assertEquals("Morgan Student", payload.get("reviewerName").textValue());
        assertEquals("2026-01-02", payload.get("createdAt").textValue());
        assertEquals("2026-01-03", payload.get("modifiedAt").textValue());
        assertEquals("LIKE", payload.get("userReaction").textValue());

        ReviewDTO roundTrip = mapper.treeToValue(payload, ReviewDTO.class);
        assertEquals(dto.getUserId(), roundTrip.getUserId());
        assertEquals(dto.getClassId(), roundTrip.getClassId());
        assertEquals(dto.getClassName(), roundTrip.getClassName());
        assertEquals(dto.getInstructorName(), roundTrip.getInstructorName());
        assertEquals(dto.getRating(), roundTrip.getRating());
        assertEquals(dto.getTeacherScore(), roundTrip.getTeacherScore());
        assertEquals(dto.getContentScore(), roundTrip.getContentScore());
        assertEquals(dto.getPacingScore(), roundTrip.getPacingScore());
        assertEquals(dto.getReviewText(), roundTrip.getReviewText());
        assertEquals(dto.getLikes(), roundTrip.getLikes());
        assertEquals(dto.getDislikes(), roundTrip.getDislikes());
        assertEquals(dto.getReviewerName(), roundTrip.getReviewerName());
        assertEquals(dto.getCreatedAt(), roundTrip.getCreatedAt());
        assertEquals(dto.getModifiedAt(), roundTrip.getModifiedAt());
        assertEquals(dto.getUserReaction(), roundTrip.getUserReaction());
    }
}
