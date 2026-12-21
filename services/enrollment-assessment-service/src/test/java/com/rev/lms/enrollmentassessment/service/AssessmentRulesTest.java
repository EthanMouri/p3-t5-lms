/** Small boundary checks for server deadlines, partial grading, and exact color thresholds. */
package com.rev.lms.enrollmentassessment.service;

import static org.junit.jupiter.api.Assertions.*;

import com.rev.lms.enrollmentassessment.utils.AssessmentRules;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

class AssessmentRulesTest {
    @Test
    void dueDateAlwaysCapsTimeLimit() {
        Instant start = Instant.parse("2026-12-06T12:00:00Z");
        assertEquals(
                start.plusSeconds(30), AssessmentRules.deadline(start, start.plusSeconds(30), 10));
        assertEquals(
                start.plusSeconds(100),
                AssessmentRules.deadline(start, start.plusSeconds(100), null));
        assertEquals("OPEN", AssessmentRules.window(start, start.plusSeconds(60), start));
        assertEquals(
                "CLOSED",
                AssessmentRules.window(start, start.plusSeconds(60), start.plusSeconds(60)));
    }

    @Test
    void unansweredQuestionsEarnZero() {
        assertEquals(1, AssessmentRules.grade(Map.of("one", "a", "two", "b"), Map.of("one", "a")));
    }

    @Test
    void exactThresholdsDoNotOverlap() {
        assertEquals("red", AssessmentRules.scoreBand(64, 100));
        assertEquals("yellow", AssessmentRules.scoreBand(65, 100));
        assertEquals("light-green", AssessmentRules.scoreBand(80, 100));
        assertEquals("dark-green", AssessmentRules.scoreBand(90, 100));
        assertEquals("red", AssessmentRules.scoreBand(0, 0));
    }

    @Test
    void deadlineRejectsMissingOrInvalidWindowValues() {
        Instant start = Instant.parse("2026-12-06T12:00:00Z");
        Instant due = start.plusSeconds(60);

        assertThrows(IllegalArgumentException.class,
                () -> AssessmentRules.deadline(null, due, null));
        assertThrows(IllegalArgumentException.class,
                () -> AssessmentRules.deadline(start, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> AssessmentRules.deadline(due, start, null));
        assertThrows(IllegalArgumentException.class,
                () -> AssessmentRules.deadline(start, due, 0));
        assertEquals(due, AssessmentRules.deadline(start, due, 1));
    }
}
