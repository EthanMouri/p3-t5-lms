/** Ensures seeded UTC grades compare correctly on laptops in different time zones. */
package com.rev.lms_backend.repository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.time.*;
import java.util.*;

class AssessmentSqlRepositoryTest {
    @Test
    void seededTimestampIsReadAsUtcCalendarTimeAndFeedbackBindsTheSameClockValue()
            throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        var repository = new AssessmentSqlRepository(jdbc);
        LocalDateTime clock = LocalDateTime.of(2026, 12, 6, 12, 0);
        ResultSet row = mock(ResultSet.class);
        when(row.getObject(1, LocalDateTime.class)).thenReturn(clock);
        when(row.getString(2)).thenReturn("attempt");
        when(jdbc.query(
                        anyString(),
                        org.mockito.ArgumentMatchers.<RowMapper<Object[]>>any(),
                        eq(7),
                        eq(31)))
                .thenAnswer(
                        call -> {
                            RowMapper<Object[]> mapper = call.getArgument(1);
                            return Collections.singletonList(mapper.mapRow(row, 0));
                        });
        repository.cacheGrade(
                7, 31, "attempt", 3, 4, "Revised feedback", clock.toInstant(ZoneOffset.UTC));
        verify(jdbc)
                .update(
                        contains("UPDATE grades"),
                        eq(3),
                        eq(4),
                        eq("Revised feedback"),
                        eq(clock),
                        eq("attempt"),
                        eq(7),
                        eq(31));
        verify(row).getObject(1, LocalDateTime.class);
        verify(row, never()).getTimestamp(anyInt());
    }

    @Test
    void anOlderAttemptCannotReplaceANewerSeededGrade() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        var repository = new AssessmentSqlRepository(jdbc);
        LocalDateTime clock = LocalDateTime.of(2026, 12, 6, 12, 0);
        when(jdbc.query(
                        anyString(),
                        org.mockito.ArgumentMatchers.<RowMapper<Object[]>>any(),
                        eq(7),
                        eq(31)))
                .thenReturn(Collections.singletonList(new Object[] {clock, "latest"}));
        repository.cacheGrade(
                7, 31, "old", 1, 4, "Old feedback", clock.minusDays(1).toInstant(ZoneOffset.UTC));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }
}
