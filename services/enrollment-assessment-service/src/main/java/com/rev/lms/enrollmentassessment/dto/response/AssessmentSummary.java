/** Small module-row metadata, availability, latest score, and this student's allowance. */
package com.rev.lms.enrollmentassessment.dto.response;

/** Immutable HTTP data; authentication and audit values are supplied by the service. */
public record AssessmentSummary(
        int id,
        int courseId,
        String moduleId,
        String title,
        String description,
        java.time.Instant startAt,
        java.time.Instant dueAt,
        Integer timeLimitMinutes,
        int maxAttempts,
        int questionCount,
        int attemptsRemaining,
        AssessmentScore latestScore,
        String activeAttemptId,
        boolean completed,
        boolean archived,
        long version,
        String publicationStatus) {
    /** Compatibility constructor for readers that do not attach publication metadata. */
    public AssessmentSummary(
            int id,
            int course,
            String module,
            String title,
            String description,
            java.time.Instant start,
            java.time.Instant due,
            Integer limit,
            int allowed,
            int count,
            int remaining,
            AssessmentScore score,
            String active,
            boolean completed,
            boolean archived,
            long version) {
        this(
                id,
                course,
                module,
                title,
                description,
                start,
                due,
                limit,
                allowed,
                count,
                remaining,
                score,
                active,
                completed,
                archived,
                version,
                "Published");
    }
}
