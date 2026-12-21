/**
 * Finalizes overdue attempts and retries SQL grade/notification synchronization without a browser.
 */
package com.rev.lms.enrollmentassessment.service;

import com.rev.lms.enrollmentassessment.repository.AssessmentAttemptRepository;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;

@Service
public class AssessmentExpiryJob {
    private final AssessmentAttemptRepository attempts;
    private final AssessmentAttemptService service;
    private final AssessmentGradeSyncService sync;
    private final Clock clock;
    private static final java.util.logging.Logger LOG =
            java.util.logging.Logger.getLogger(AssessmentExpiryJob.class.getName());

    public AssessmentExpiryJob(
            AssessmentAttemptRepository attempts,
            AssessmentAttemptService service,
            AssessmentGradeSyncService sync,
            Clock clock) {
        this.attempts = attempts;
        this.service = service;
        this.sync = sync;
        this.clock = clock;
    }

    /** Resumes after a server restart; CAS grading and SQL event IDs make overlap/retry safe. */
    @Scheduled(fixedDelay = 5000, initialDelay = 5000)
    public void run() {
        try {
            for (var attempt : attempts.expired(clock.instant()))
                try {
                    service.expireIfNeeded(attempt);
                } catch (RuntimeException failure) {
                    LOG.warning(
                            "Will retry expired assessment attempt " + attempt.getString("_id"));
                }
            for (var attempt : attempts.unsynced())
                try {
                    sync.sync(attempt);
                } catch (RuntimeException failure) {
                    LOG.warning("Will retry assessment grade sync " + attempt.getString("_id"));
                }
        } catch (RuntimeException failure) {
            LOG.fine("Assessment storage is not ready; expiry scan will retry.");
        }
    }
}
