/** Pure timing, grading, and score rules shared by services and focused unit tests. */
package com.rev.lms.enrollmentassessment.utils;

import java.time.Instant;
import java.util.Map;

/** Contains no browser clock, database access, or mutable application state. */
public final class AssessmentRules {
    private AssessmentRules() {}

    /** A due date always caps an optional personal time limit. */
    public static Instant deadline(Instant started, Instant due, Integer minutes) {
        if (started == null
                || due == null
                || !started.isBefore(due)
                || minutes != null && minutes < 1)
            throw new IllegalArgumentException(
                    "Use a future deadline and a positive time limit, or no limit.");
        if (minutes == null) return due;
        Instant personal = started.plusSeconds(minutes.longValue() * 60);
        return personal.isBefore(due) ? personal : due;
    }

    /** Opens inclusively at the start and closes at the due instant. */
    public static String window(Instant start, Instant due, Instant now) {
        if (now.isBefore(start)) return "NOT_OPEN";
        return now.isBefore(due) ? "OPEN" : "CLOSED";
    }

    /** Unanswered questions earn zero; the answer key remains server-side. */
    public static int grade(Map<String, String> key, Map<String, String> answers) {
        return (int)
                key.entrySet().stream()
                        .filter(entry -> entry.getValue().equals(answers.get(entry.getKey())))
                        .count();
    }

    /** Exact 90% belongs to the dark-green band; text remains visible with every color. */
    public static String scoreBand(int earned, int total) {
        double percent = total > 0 ? earned * 100.0 / total : 0;
        return percent < 65
                ? "red"
                : percent < 80 ? "yellow" : percent < 90 ? "light-green" : "dark-green";
    }
}
