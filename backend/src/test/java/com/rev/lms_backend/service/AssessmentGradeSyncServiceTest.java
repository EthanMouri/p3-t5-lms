package com.rev.lms_backend.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rev.lms_backend.repository.AssessmentAttemptRepository;
import com.rev.lms_backend.repository.AssessmentSqlRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

class AssessmentGradeSyncServiceTest {

    private final AssessmentSqlRepository sql =
            org.mockito.Mockito.mock(AssessmentSqlRepository.class);
    private final AssessmentAttemptRepository attempts =
            org.mockito.Mockito.mock(AssessmentAttemptRepository.class);
    private final NotifPublisher notifications = org.mockito.Mockito.mock(NotifPublisher.class);
    private AssessmentGradeSyncService service;

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.reset(sql, attempts, notifications);
        PlatformTransactionManager manager =
                org.mockito.Mockito.mock(PlatformTransactionManager.class);
        when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        service = new AssessmentGradeSyncService(
                sql, attempts, notifications, manager,
                Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void nonSubmittedAttemptsAreIgnored() {
        service.sync(new Document("_id", "attempt").append("status", "IN_PROGRESS"));

        verify(sql, never()).lockStudent(anyInt());
        verify(attempts, never()).find(any());
        verify(attempts, never()).markSynced(any());
    }

    @Test
    void submittedGradeIsCachedAndNotifiedOnlyWhenItsEventIsClaimed() {
        Document latest = latestAttempt();
        when(attempts.find("attempt-1")).thenReturn(latest);
        when(sql.claimGradeEvent(eq("attempt-1"), eq(7), eq(31), any())).thenReturn(true);

        service.sync(new Document("_id", "attempt-1").append("status", "SUBMITTED")
                .append("assessment_id", 7).append("student_id", 31));

        verify(sql).lockStudent(31);
        verify(sql).cacheGrade(7, 31, "attempt-1", 3, 4, "Good work",
                Instant.parse("2026-12-07T11:00:00Z"));
        verify(notifications).notifyGradePosted(31, "Quiz", 3, 4);
        verify(attempts).markSynced(latest);
    }

    @Test
    void retryDoesNotDuplicateAnAlreadyClaimedNotification() {
        Document latest = latestAttempt();
        when(attempts.find("attempt-1")).thenReturn(latest);
        when(sql.claimGradeEvent(eq("attempt-1"), eq(7), eq(31), any())).thenReturn(false);

        service.sync(new Document("_id", "attempt-1").append("status", "SUBMITTED")
                .append("assessment_id", 7).append("student_id", 31));

        verify(notifications, never())
                .notifyGradePosted(anyInt(), any(), anyInt(), anyInt());
        verify(attempts).markSynced(latest);
    }

    private static Document latestAttempt() {
        return new Document("_id", "attempt-1")
                .append("status", "SUBMITTED")
                .append("assessment_id", 7)
                .append("student_id", 31)
                .append("earned_points", 3)
                .append("total_points", 4)
                .append("feedback", "Good work")
                .append("submitted_at", Date.from(Instant.parse("2026-12-07T11:00:00Z")))
                .append("title", "Quiz");
    }
}
