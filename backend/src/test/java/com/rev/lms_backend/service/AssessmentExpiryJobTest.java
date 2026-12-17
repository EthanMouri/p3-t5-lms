package com.rev.lms_backend.service;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rev.lms_backend.repository.AssessmentAttemptRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.Test;

class AssessmentExpiryJobTest {

    private final AssessmentAttemptRepository attempts =
            org.mockito.Mockito.mock(AssessmentAttemptRepository.class);
    private final AssessmentAttemptService service =
            org.mockito.Mockito.mock(AssessmentAttemptService.class);
    private final AssessmentGradeSyncService sync =
            org.mockito.Mockito.mock(AssessmentGradeSyncService.class);
    private final AssessmentExpiryJob job =
            new AssessmentExpiryJob(attempts, service, sync,
                    Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneOffset.UTC));

    @Test
    void expiryAndSyncFailuresAreIsolatedPerAttempt() {
        Document first = new Document("_id", "expired-1");
        Document second = new Document("_id", "expired-2");
        Document unsynced = new Document("_id", "grade-1");
        when(attempts.expired(Instant.parse("2026-12-07T12:00:00Z")))
                .thenReturn(List.of(first, second));
        when(attempts.unsynced()).thenReturn(List.of(unsynced));
        doThrow(new IllegalStateException("mongo retry"))
                .when(service).expireIfNeeded(first);
        doThrow(new IllegalStateException("sql retry"))
                .when(sync).sync(unsynced);

        job.run();

        verify(service).expireIfNeeded(first);
        verify(service).expireIfNeeded(second);
        verify(sync).sync(unsynced);
    }

    @Test
    void storageFailureStopsTheScanWithoutEscapingTheScheduler() {
        when(attempts.expired(Instant.parse("2026-12-07T12:00:00Z")))
                .thenThrow(new IllegalStateException("MongoDB unavailable"));

        job.run();

        verify(attempts, never()).unsynced();
    }

    @Test
    void emptyScansAreAValidNoOp() {
        when(attempts.expired(Instant.parse("2026-12-07T12:00:00Z")))
                .thenReturn(List.of());
        when(attempts.unsynced()).thenReturn(List.of());

        job.run();

        verify(service, never()).expireIfNeeded(org.mockito.ArgumentMatchers.any());
        verify(sync, never()).sync(org.mockito.ArgumentMatchers.any());
    }
}
