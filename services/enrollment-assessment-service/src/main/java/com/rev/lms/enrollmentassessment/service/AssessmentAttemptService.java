/** Starts/resumes owned attempts and enforces server-side autosave, grading, and deadlines. */
package com.rev.lms.enrollmentassessment.service;

import static com.rev.lms.enrollmentassessment.utils.AssessmentDocuments.*;

import com.rev.lms.enrollmentassessment.dto.request.AssessmentAnswersRequest;
import com.rev.lms.enrollmentassessment.dto.response.*;
import com.rev.lms.enrollmentassessment.enums.Roles;
import com.rev.lms.enrollmentassessment.service.CourseAccessService.Actor;
import com.rev.lms.enrollmentassessment.repository.*;
import com.rev.lms.enrollmentassessment.utils.AssessmentRules;

import org.bson.Document;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.*;
import java.util.*;

@Service
public class AssessmentAttemptService {
    private final CourseAccessService access;
    private final AssessmentAuthoringService authoring;
    private final AssessmentAttemptRepository attempts;
    private final AssessmentSqlRepository sql;
    private final ModuleSqlRepository modules;
    private final AssessmentGradeSyncService sync;
    private final TransactionTemplate transactions;
    private final Clock clock;
    private static final java.util.logging.Logger LOG =
            java.util.logging.Logger.getLogger(AssessmentAttemptService.class.getName());

    public AssessmentAttemptService(
            CourseAccessService access,
            AssessmentAuthoringService authoring,
            AssessmentAttemptRepository attempts,
            AssessmentSqlRepository sql,
            ModuleSqlRepository modules,
            AssessmentGradeSyncService sync,
            PlatformTransactionManager manager,
            Clock clock) {
        this.access = access;
        this.authoring = authoring;
        this.attempts = attempts;
        this.sql = sql;
        this.modules = modules;
        this.sync = sync;
        this.transactions = new TransactionTemplate(manager);
        this.clock = clock;
    }

    /** Admins/teachers preview assessments; only enrolled student accounts consume attempts. */
    private Actor student(Principal principal, int course) {
        Actor user = access.requireCurrent(principal);
        if (user.getRoles() != Roles.STUDENT)
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Use an enrolled student account to take an assessment.");
        access.requireReader(principal, course);
        return user;
    }

    /**
     * A start reserves one per-assessment allowance, with an immutable question/schedule snapshot.
     */
    public AssessmentAttemptResponse start(Principal principal, int id, String request) {
        var ref = authoring.reference(id);
        Actor user = student(principal, ref.courseId());
        uuid(request);
        Document result =
                transactions.execute(
                        status -> {
                            sql.lockAssessment(id);
                            if (!sql.lockEnrollment(ref.courseId(), user.getUserId()))
                                throw new ResponseStatusException(
                                        HttpStatus.FORBIDDEN,
                                        "Enroll before taking this assessment.");
                            Document prior = attempts.byRequest(id, user.getUserId(), request);
                            if (prior != null) return prior;
                            Document active = attempts.active(id, user.getUserId());
                            if (active != null) return active;
                            Document assessment = authoring.published(id);
                            Instant now = clock.instant();
                            if (authoring.reference(id).archived()
                                    || assessment.get("deleted_at") != null)
                                throw new ResponseStatusException(
                                        HttpStatus.CONFLICT, "This assessment has been deleted.");
                            if (!"OPEN"
                                    .equals(
                                            AssessmentRules.window(
                                                    instant(assessment, "start_at"),
                                                    instant(assessment, "due_by"),
                                                    now)))
                                throw new ResponseStatusException(
                                        HttpStatus.FORBIDDEN,
                                        "This assessment is outside its availability window.");
                            if (attempts.count(id, user.getUserId())
                                    >= integer(assessment, "max_attempts", 3))
                                throw new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "You have used all attempts allowed for this assessment.");
                            Instant deadline =
                                    AssessmentRules.deadline(
                                            now,
                                            instant(assessment, "due_by"),
                                            (Integer) assessment.get("time_limit_minutes"));
                            Document snapshot =
                                    new Document(
                                                    "question",
                                                    com.rev.lms.enrollmentassessment.utils
                                                            .AssessmentQuestionSelector.select(
                                                            assessment,
                                                            new java.security.SecureRandom()))
                                            .append("version", version(assessment));
                            Date date = Date.from(now);
                            String attemptId = UUID.randomUUID().toString();
                            Document created =
                                    new Document("_id", attemptId)
                                            .append("request_id", request)
                                            .append("assessment_id", id)
                                            .append("class_id", ref.courseId())
                                            .append("module_id", ref.moduleId())
                                            .append("student_id", user.getUserId())
                                            .append(
                                                    "title",
                                                    assessment.getString("assessment_name"))
                                            .append(
                                                    "description",
                                                    assessment.getString("description"))
                                            .append("status", "IN_PROGRESS")
                                            .append("started_at", date)
                                            .append("deadline_at", Date.from(deadline))
                                            .append("submitted_at", null)
                                            .append("snapshot", snapshot)
                                            .append("answers", new Document())
                                            .append("answer_revision", 0)
                                            .append("earned_points", null)
                                            .append("total_points", questions(snapshot).size())
                                            .append("feedback", "")
                                            .append("grade_synced", false)
                                            .append("created_at", date)
                                            .append("created_by", user.getUserId())
                                            .append("modified_at", date)
                                            .append("modified_by", user.getUserId());
                            attempts.insert(created);
                            return created;
                        });
        return response(expireIfNeeded(result), authoring.published(id));
    }

    /**
     * Loading an owned expired attempt finalizes it, so a restarted server returns a stable result.
     */
    public AssessmentAttemptResponse load(Principal principal, int id, String attemptId) {
        var ref = authoring.reference(id);
        Actor user = access.requireEnrollment(principal, ref.courseId());
        if(user.getRoles()!=Roles.STUDENT) throw CourseAccessService.forbidden();
        Document attempt = owned(id, attemptId, user.getUserId());
        if(!"SUBMITTED".equals(attempt.getString("status"))) student(principal, ref.courseId());
        return response(expireIfNeeded(attempt), authoring.published(id));
    }

    /**
     * Every accepted answer save increments a revision and checks the deadline in the atomic Mongo
     * filter.
     */
    public AssessmentAttemptResponse save(
            Principal principal, int id, String attemptId, AssessmentAnswersRequest input) {
        var ref = authoring.reference(id);
        int user = student(principal, ref.courseId()).getUserId();
        Document current = owned(id, attemptId, user);
        current = expireIfNeeded(current);
        if (!"IN_PROGRESS".equals(current.getString("status")))
            return response(current, authoring.published(id));
        Map<String, String> answers = clean(current, input.answers());
        Document saved =
                attempts.saveAnswers(attemptId, user, input.revision(), answers, clock.instant());
        if (saved == null) {
            Document latest = expireIfNeeded(owned(id, attemptId, user));
            if ("SUBMITTED".equals(latest.getString("status")))
                return response(latest, authoring.published(id));
            throw conflict();
        }
        return response(saved, authoring.published(id));
    }

    /**
     * Manual submission may include unanswered questions; they earn zero, as they do on timeout.
     */
    public AssessmentAttemptResponse submit(
            Principal principal, int id, String attemptId, AssessmentAnswersRequest input) {
        var ref = authoring.reference(id);
        int user = student(principal, ref.courseId()).getUserId();
        Document current = owned(id, attemptId, user);
        return response(finish(current, input), authoring.published(id));
    }

    /**
     * Called by the scheduler and authorized read paths, never with a browser-supplied user
     * identity.
     */
    public Document expireIfNeeded(Document current) {
        if ("IN_PROGRESS".equals(current.getString("status"))
                && !clock.instant().isBefore(instant(current, "deadline_at")))
            return finish(current, null);
        return current;
    }

    /** Only one revision can transition to SUBMITTED; retries return that same result. */
    private Document finish(Document current, AssessmentAnswersRequest input) {
        for (int retry = 0; retry < 4; retry++) {
            if ("SUBMITTED".equals(current.getString("status"))) {
                trySync(current);
                return current;
            }
            Instant now = clock.instant();
            boolean expired = !now.isBefore(instant(current, "deadline_at"));
            if (!expired && input == null) return current;
            long revision = ((Number) current.get("answer_revision")).longValue();
            if (!expired && input.revision() != revision) throw conflict();
            // After the deadline, only choices already saved on the server may affect the grade.
            Map<String, String> answers =
                    expired ? answers(current) : clean(current, input.answers());
            Document snapshot = current.get("snapshot", Document.class);
            int earned = AssessmentRules.grade(answerKey(snapshot), answers);
            Instant submitted = expired ? instant(current, "deadline_at") : now;
            Document saved =
                    attempts.finish(
                            current.getString("_id"),
                            revision,
                            answers,
                            earned,
                            questions(snapshot).size(),
                            submitted,
                            now,
                            expired);
            if (saved != null) {
                trySync(saved);
                return saved;
            }
            current = attempts.find(current.getString("_id"));
            if (current == null) throw missing();
        }
        throw conflict();
    }

    /**
     * SQL cache failures do not lose a graded Mongo attempt; the background retry will reconcile
     * it.
     */
    private void trySync(Document attempt) {
        try {
            sync.sync(attempt);
        } catch (RuntimeException failure) {
            LOG.warning(
                    "Assessment grade is saved; SQL/notification sync will retry for attempt "
                            + attempt.getString("_id"));
        }
    }

    /** Returns public questions and this student's choices, with no correct-option IDs. */
    public AssessmentAttemptResponse response(Document attempt, Document assessment) {
        String status = attempt.getString("status");
        Document snapshot = attempt.get("snapshot", Document.class);
        Object score = attempt.get("earned_points");
        int remaining =
                (int)
                        Math.max(
                                0,
                                (long) integer(assessment, "max_attempts", 3)
                                        - attempts.count(
                                                integer(attempt, "assessment_id", 0),
                                                integer(attempt, "student_id", 0)));
        return new AssessmentAttemptResponse(
                attempt.getString("_id"),
                integer(attempt, "assessment_id", 0),
                integer(attempt, "class_id", 0),
                attempt.getString("module_id"),
                attempt.getString("title"),
                attempt.getString("description"),
                status,
                instant(attempt, "started_at"),
                instant(attempt, "deadline_at"),
                instant(attempt, "submitted_at"),
                clock.instant(),
                ((Number) attempt.get("answer_revision")).longValue(),
                publicQuestions(questions(snapshot)),
                answers(attempt),
                score instanceof Number n ? n.intValue() : null,
                integer(attempt, "total_points", 0),
                attempt.getString("feedback"),
                remaining);
    }

    /** Rejects forged question/choice IDs rather than silently accepting ungradable data. */
    private Map<String, String> clean(Document attempt, Map<String, String> raw) {
        Map<String, String> result = new LinkedHashMap<>();
        if (raw == null) return result;
        Map<String, Set<String>> allowed = new HashMap<>();
        for (Document q : questions(attempt.get("snapshot", Document.class)))
            allowed.put(
                    q.getString("id"),
                    new HashSet<>(
                            q.getList("options", Document.class).stream()
                                    .map(o -> o.getString("id"))
                                    .toList()));
        for (var entry : raw.entrySet()) {
            if (!allowed.containsKey(entry.getKey()))
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Unknown question in saved answers.");
            if (entry.getValue() == null || entry.getValue().isBlank()) continue;
            if (!allowed.get(entry.getKey()).contains(entry.getValue()))
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Choose a valid answer option.");
            result.put(entry.getKey(), entry.getValue());
        }
        return result;
    }

    private Document owned(int id, String attempt, int user) {
        uuid(attempt);
        Document found = attempts.owned(attempt, id, user);
        if (found == null) throw missing();
        return found;
    }

    private void uuid(String value) {
        try {
            if (value == null || !UUID.fromString(value).toString().equalsIgnoreCase(value))
                throw new IllegalArgumentException();
        } catch (IllegalArgumentException failure) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Use a valid request/attempt UUID.");
        }
    }

    private ResponseStatusException conflict() {
        return new ResponseStatusException(
                HttpStatus.CONFLICT,
                "This attempt changed in another request or tab. Reload its saved answers before"
                        + " continuing.");
    }

    private ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment attempt not found.");
    }
}
