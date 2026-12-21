/** Provides assessment-only completion rosters and feedback to course owners and administrators. */
package com.rev.lms.enrollmentassessment.service;

import static com.rev.lms.enrollmentassessment.utils.AssessmentDocuments.*;

import com.rev.lms.enrollmentassessment.dto.request.AssessmentFeedbackRequest;
import com.rev.lms.enrollmentassessment.dto.response.*;
import com.rev.lms.enrollmentassessment.repository.*;

import org.bson.Document;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.Clock;
import java.util.*;

@Service
public class AssessmentRosterService {
    private final CourseAccessService access;
    private final AssessmentAuthoringService authoring;
    private final AssessmentSqlRepository sql;
    private final AssessmentAttemptRepository attempts;
    private final AssessmentAttemptService service;
    private final AssessmentReaderService reader;
    private final AssessmentGradeSyncService sync;
    private final Clock clock;

    public AssessmentRosterService(
            CourseAccessService access,
            AssessmentAuthoringService authoring,
            AssessmentSqlRepository sql,
            AssessmentAttemptRepository attempts,
            AssessmentAttemptService service,
            AssessmentReaderService reader,
            AssessmentGradeSyncService sync,
            Clock clock) {
        this.access = access;
        this.authoring = authoring;
        this.sql = sql;
        this.attempts = attempts;
        this.service = service;
        this.reader = reader;
        this.sync = sync;
        this.clock = clock;
    }

    /**
     * Missing attempts still produce a Not completed student row. No lesson progress is queried.
     */
    public AssessmentRosterResponse roster(Principal principal, int id) {
        var ref = authoring.reference(id);
        access.requireManager(principal, ref.courseId());
        Document assessment = authoring.published(id);
        List<Document> all =
                attempts.forAssessment(id).stream().map(service::expireIfNeeded).toList();
        List<AssessmentRosterStudent> students =
                sql.roster(ref.courseId()).stream()
                        .map(
                                row -> {
                                    int student = (Integer) row.get("id");
                                    List<Document> mine =
                                            all.stream()
                                                    .filter(
                                                            a ->
                                                                    integer(a, "student_id", 0)
                                                                            == student)
                                                    .toList();
                                    return new AssessmentRosterStudent(
                                            student,
                                            (String) row.get("name"),
                                            (String) row.get("email"),
                                            mine.stream()
                                                    .anyMatch(
                                                            a ->
                                                                    "SUBMITTED"
                                                                            .equals(
                                                                                    a.getString(
                                                                                            "status"))),
                                            mine.stream()
                                                    .anyMatch(
                                                            a ->
                                                                    "IN_PROGRESS"
                                                                            .equals(
                                                                                    a.getString(
                                                                                            "status"))),
                                            Math.max(
                                                    0,
                                                    integer(assessment, "max_attempts", 3)
                                                            - mine.size()),
                                            mine.stream()
                                                    .map(a -> service.response(a, assessment))
                                                    .toList());
                                })
                        .toList();
        return new AssessmentRosterResponse(reader.summary(assessment, List.of()), students);
    }

    /**
     * Feedback may be cleared, but may not target another assessment or a student with no such
     * attempt.
     */
    public void feedback(Principal principal, int id, AssessmentFeedbackRequest input) {
        var ref = authoring.reference(id);
        int author = access.requireManager(principal, ref.courseId()).getUserId();
        String comment = input.feedback() == null ? "" : input.feedback().trim();
        if (comment.length() > 2000)
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Feedback must be at most 2000 characters.");
        if (!attempts.feedback(
                input.attemptId(), id, input.studentId(), comment, author, clock.instant()))
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Submitted assessment attempt not found for this student.");
        // Failure leaves grade_synced=false; the scheduled retry retains and synchronizes feedback.
        try {
            sync.sync(attempts.find(input.attemptId()));
        } catch (RuntimeException failure) {
            java.util.logging.Logger.getLogger(getClass().getName())
                    .warning("Feedback saved; SQL synchronization will retry.");
        }
    }
}
