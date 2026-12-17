package com.rev.lms_backend.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

class LessonCompletionRepositoryTest {

    @Test
    void completedQueriesOnlyRowsBelongingToTheSpecifiedUserAndCourse() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        LessonCompletionRepository repository = new LessonCompletionRepository(jdbc);
        when(jdbc.queryForList(anyString(), eq(String.class), eq(3), eq(12)))
                .thenReturn(List.of("lesson-a", "lesson-b"));

        assertEquals(List.of("lesson-a", "lesson-b"), repository.completed(3, 12));
        verify(jdbc).queryForList(
                startsWith("SELECT c.lesson_id"),
                eq(String.class),
                eq(3),
                eq(12));
    }

    @Test
    void setDeletesOrUpsertsCompletionUsingTheAuthenticatedUserForAuditFields() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        LessonCompletionRepository repository = new LessonCompletionRepository(jdbc);

        repository.set(3, "lesson-a", 12, false);
        verify(jdbc).update(
                startsWith("DELETE FROM lesson_completion"),
                eq(3),
                eq("lesson-a"),
                eq(12));

        repository.set(3, "lesson-b", 12, true);
        verify(jdbc).update(
                startsWith("INSERT INTO lesson_completion"),
                eq(12),
                eq(3),
                eq("lesson-b"),
                eq(12),
                eq(12),
                eq(12));
    }
}
