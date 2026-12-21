package com.rev.lms.enrollmentassessment.service;
import com.rev.lms.enrollmentassessment.repository.AssessmentAttemptRepository;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class AssessmentExpiryJobTest {
    @Test void retriesEachExpiredAndUnsyncedAttemptIndependently(){
        var attempts=mock(AssessmentAttemptRepository.class);
        var service=mock(AssessmentAttemptService.class);
        var sync=mock(AssessmentGradeSyncService.class);
        var clock=Clock.fixed(Instant.parse("2026-12-20T12:00:00Z"),ZoneOffset.UTC);
        var first=new Document("_id","first");var second=new Document("_id","second");
        when(attempts.expired(clock.instant())).thenReturn(List.of(first,second));
        when(attempts.unsynced()).thenReturn(List.of(first,second));
        when(service.expireIfNeeded(first)).thenThrow(new IllegalStateException());
        doThrow(new IllegalStateException()).when(sync).sync(first);
        var job=new AssessmentExpiryJob(attempts,service,sync,clock);
        assertDoesNotThrow(job::run);
        verify(service).expireIfNeeded(second);verify(sync).sync(second);
        when(attempts.expired(clock.instant())).thenThrow(new IllegalStateException());
        assertDoesNotThrow(job::run);verify(sync,times(1)).sync(second);
    }
}
