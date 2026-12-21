/**
 * Builds module-row availability/score data without exposing another student's attempts or answer
 * keys.
 */
package com.rev.lms.enrollmentassessment.service;

import static com.rev.lms.enrollmentassessment.utils.AssessmentDocuments.*;

import com.rev.lms.enrollmentassessment.dto.response.*;
import com.rev.lms.enrollmentassessment.enums.Roles;
import com.rev.lms.enrollmentassessment.repository.*;

import org.bson.Document;
import org.springframework.stereotype.Service;

import java.security.Principal;
import java.time.*;
import java.util.*;

@Service
public class AssessmentReaderService {
    private final CourseAccessService access;
    private final AssessmentContentRepository content;
    private final AssessmentAttemptRepository attempts;
    private final AssessmentAttemptService service;
    private final AssessmentAuthoringService authoring;
    private final Clock clock;
    private final AssessmentPublicationService publication;

    public AssessmentReaderService(
            CourseAccessService access,
            AssessmentContentRepository content,
            AssessmentAttemptRepository attempts,
            AssessmentAttemptService service,
            AssessmentAuthoringService authoring,
            Clock clock,
            AssessmentPublicationService publication) {
        this.access = access;
        this.content = content;
        this.attempts = attempts;
        this.service = service;
        this.authoring = authoring;
        this.clock = clock;
        this.publication = publication;
    }

    /** One content read and one owned-history read supply every assessment row in a course. */
    public Map<Integer, AssessmentSummary> forCourse(Principal principal, int course) {
        return forCourse(principal, course, false);
    }

    public Map<Integer, AssessmentSummary> forCourse(
            Principal principal, int course, boolean editing) {
        if (editing) access.requireManager(principal, course);
        access.requireReader(principal, course);
        var user = access.requireCurrent(principal);
        List<Document> mine =
                user.getRoles() == Roles.STUDENT
                        ? attempts.forStudent(course, user.getUserId()).stream()
                                .map(service::expireIfNeeded)
                                .toList()
                        : List.of();
        Map<Integer, AssessmentSummary> result = new LinkedHashMap<>();
        for (Document root : content.summaries(course)) {
            Document selected =
                    root.get(editing ? "draft_summary" : "published_summary", Document.class);
            if (selected == null) continue;
            Document d = publication.identify(root, selected);
            if (!editing) d.put("publication_status", "Published");
            int id = integer(d, "assessment_id", 0);
            result.put(
                    id,
                    summary(
                            d,
                            mine.stream()
                                    .filter(a -> integer(a, "assessment_id", 0) == id)
                                    .toList()));
        }
        return result;
    }

    /** A manager gets metadata only; student results contain only their own snapshots/choices. */
    public AssessmentDetailResponse detail(Principal principal, int id) {
        var ref = authoring.reference(id);
        var user = access.requireEnrollment(principal, ref.courseId());
        boolean historical=false;
        if(user.getRoles()==Roles.STUDENT) {
            try { access.requireReader(principal,ref.courseId()); }
            catch(org.springframework.web.server.ResponseStatusException denied) {
                if(denied.getStatusCode()!=org.springframework.http.HttpStatus.FORBIDDEN ||
                        attempts.ownedHistory(id,user.getUserId()).stream().noneMatch(a->"SUBMITTED".equals(a.getString("status")))) throw denied;
                historical=true;
            }
        }
        Document root = authoring.stored(id);
        Document assessment =
                user.getRoles() == Roles.STUDENT
                        ? authoring.published(id)
                        : publication.identify(
                                root,
                                root.get(
                                        root.get("published") == null ? "draft" : "published",
                                        Document.class));
        if (user.getRoles() == Roles.STUDENT) assessment.put("publication_status", "Published");
        List<Document> mine =
                user.getRoles() == Roles.STUDENT
                        ? attempts.ownedHistory(id, user.getUserId()).stream()
                                .map(service::expireIfNeeded)
                                .toList()
                        : List.of();
        if(historical) {
            mine=mine.stream().filter(a->"SUBMITTED".equals(a.getString("status"))).toList();
            assessment=new Document(assessment).append("deleted_at",Date.from(clock.instant()));
        }
        Document responseAssessment=assessment;
        return new AssessmentDetailResponse(
                summary(responseAssessment, mine),
                mine.stream().map(a -> service.response(a, responseAssessment)).toList());
    }

    /** A dedicated manager preview never consumes a student attempt or exposes a key. */
    public Map<String, Object> preview(Principal principal, int id) {
        var ref = authoring.reference(id);
        access.requireManager(principal, ref.courseId());
        Document d = authoring.published(id);
        return Map.of(
                "assessment",
                summary(d, List.of()),
                "questions",
                publicQuestions(com.rev.lms.enrollmentassessment.utils.AssessmentQuestionSelector.sample(d)),
                "randomized",
                Boolean.TRUE.equals(d.getBoolean("bank_enabled")));
    }

    /**
     * Latest means latest submitted time, not the highest score or whichever row happened to arrive
     * last.
     */
    public AssessmentSummary summary(Document d, List<Document> history) {
        List<Document> submitted =
                history.stream().filter(a -> "SUBMITTED".equals(a.getString("status"))).toList();
        Document latest =
                submitted.stream()
                        .max(
                                Comparator.<Document, Instant>comparing(
                                                a -> instant(a, "submitted_at"))
                                        .thenComparing(a -> a.getString("_id")))
                        .orElse(null);
        Document active =
                history.stream()
                        .filter(a -> "IN_PROGRESS".equals(a.getString("status")))
                        .findFirst()
                        .orElse(null);
        int allowed = integer(d, "max_attempts", 3),
                remaining = Math.max(0, allowed - history.size());
        return new AssessmentSummary(
                integer(d, "assessment_id", 0),
                integer(d, "class_id", 0),
                d.getString("module_id"),
                d.getString("assessment_name"),
                d.getString("description"),
                instant(d, "start_at"),
                instant(d, "due_by"),
                (Integer) d.get("time_limit_minutes"),
                allowed,
                integer(d, "question_count", questions(d).size()),
                remaining,
                latest == null
                        ? null
                        : new AssessmentScore(
                                integer(latest, "earned_points", 0),
                                integer(latest, "total_points", 0)),
                active == null ? null : active.getString("_id"),
                latest != null,
                d.get("deleted_at") != null,
                version(d),
                d.getString("publication_status"));
    }
}
