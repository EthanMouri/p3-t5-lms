/** Mirrors canonical Mongo scores into SQL and posts each grade notification at most once. */
package com.rev.lms.enrollmentassessment.service;

import static com.rev.lms.enrollmentassessment.utils.AssessmentDocuments.*;

import com.rev.lms.enrollmentassessment.repository.*;

import org.bson.Document;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;

@Service
public class AssessmentGradeSyncService {
    private final AssessmentSqlRepository sql;
    private final AssessmentAttemptRepository attempts;
    private final EnrollmentEvents notifications;
    private final TransactionTemplate transactions;
    private final Clock clock;

    public AssessmentGradeSyncService(
            AssessmentSqlRepository sql,
            AssessmentAttemptRepository attempts,
            EnrollmentEvents notifications,
            PlatformTransactionManager manager,
            Clock clock) {
        this.sql = sql;
        this.attempts = attempts;
        this.notifications = notifications;
        this.transactions = new TransactionTemplate(manager);
        this.clock = clock;
    }

    /**
     * SQL score/cache and event claim commit together; retries cannot produce duplicate
     * notifications.
     */
    public void sync(Document attempt) {
        if (!"SUBMITTED".equals(attempt.getString("status"))) return;
        int assessment = integer(attempt, "assessment_id", 0),
                student = integer(attempt, "student_id", 0);
        String id = attempt.getString("_id");
        Document synced =
                transactions.execute(
                        status -> {
                            sql.lockStudent(student);
                            // Re-read after the mutex: a concurrent feedback save must not be
                            // overwritten by an old document.
                            Document latest = attempts.find(id);
                            sql.cacheGrade(
                                    assessment,
                                    student,
                                    id,
                                    integer(latest, "earned_points", 0),
                                    integer(latest, "total_points", 0),
                                    latest.getString("feedback"),
                                    instant(latest, "submitted_at"));
                            if (sql.claimGradeEvent(id, assessment, student, clock.instant()))
                                notifications.emit("AssessmentGraded", Integer.toString(student), java.util.Map.of("learnerId",student,"courseId",integer(latest,"class_id",0),"assessmentId",assessment,"attemptId",id,"earnedPoints",integer(latest,"earned_points",0),"totalPoints",integer(latest,"total_points",0)));
                            return latest;
                        });
        // A failure here is safe: retry sees the committed SQL event and does not notify again.
        attempts.markSynced(synced);
    }
}
