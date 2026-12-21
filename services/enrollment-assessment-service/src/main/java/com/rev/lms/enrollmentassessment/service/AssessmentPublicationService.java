/** Validates assessment-owned questions and separates editable drafts from student publication. */
package com.rev.lms.enrollmentassessment.service;

import static com.rev.lms.enrollmentassessment.utils.AssessmentDocuments.*;

import com.rev.lms.enrollmentassessment.dto.request.*;
import com.rev.lms.enrollmentassessment.dto.response.*;

import org.bson.Document;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.*;

@Service
public class AssessmentPublicationService {
    private final Clock clock;

    public AssessmentPublicationService(Clock clock) {
        this.clock = clock;
    }

    /**
     * Draft saves may retain unfinished text; publication requires complete, gradable questions.
     */
    public Document configure(AssessmentSaveRequest input, Document previous, int author) {
        boolean publish = Boolean.TRUE.equals(input.publish());
        String title = text(input.title(), 255, "Assessment name", false);
        if (input.startAt() == null
                || input.dueAt() == null
                || !input.startAt().isBefore(input.dueAt()))
            throw bad("Due by must be after opens on.");
        if (input.timeLimitMinutes() != null && input.timeLimitMinutes() < 1)
            throw bad("Use a positive time limit or leave it blank for None.");
        if (input.maxAttempts() == null || input.maxAttempts() < 1)
            throw bad("Attempts per student must be a positive whole number.");
        Map<String, Document> old = new HashMap<>();
        if (previous != null) {
            fixed(previous).forEach(q -> old.put(q.getString("id"), q));
            bank(previous).forEach(q -> old.put(q.getString("id"), q));
        }
        Set<String> seen = new HashSet<>();
        List<Document> fixed = normalize(input.fixedQuestions(), old, seen, author, publish);
        boolean enabled = Boolean.TRUE.equals(input.bankEnabled());
        List<Document> pool =
                normalize(input.bankQuestions(), old, seen, author, publish && enabled);
        int draw = input.bankDrawCount() == null ? 0 : input.bankDrawCount();
        if (draw < 0 || draw > pool.size() || enabled && publish && draw < 1)
            throw bad(
                    "Choose a bank question count from 1 to the number of questions in this"
                            + " assessment's bank.");
        int count = fixed.size() + (enabled ? draw : 0);
        if (publish && count == 0)
            throw bad("Add at least one fixed question, or enable a bank draw, before publishing.");
        return new Document("assessment_name", title)
                .append("description", text(input.description(), 1000, "Description", true))
                .append("start_at", Date.from(input.startAt()))
                .append("due_by", Date.from(input.dueAt()))
                .append("time_limit_minutes", input.timeLimitMinutes())
                .append("max_attempts", input.maxAttempts())
                .append("fixed_questions", fixed)
                .append("bank_enabled", enabled)
                .append("bank_draw_count", draw)
                .append("bank_questions", pool)
                .append("question_count", count);
    }

    /**
     * Persisted UUIDs may be retained only if they already belong to this assessment's own draft.
     */
    private List<Document> normalize(
            List<AssessmentQuestionInput> raw,
            Map<String, Document> old,
            Set<String> seen,
            int author,
            boolean strict) {
        List<Document> result = new ArrayList<>();
        if (raw == null) return result;
        for (var q : raw) {
            if (q == null) throw bad("A question is missing.");
            if (q.id() != null && !seen.add(q.id()))
                throw bad("A question can appear only once in an assessment.");
            Document before = old.get(q.id());
            String id = before == null ? UUID.randomUUID().toString() : before.getString("id");
            if (q.options() == null || q.options().size() < 2)
                throw bad("Every question needs at least two answer choices.");
            Map<String, Document> oldOptions = new HashMap<>();
            if (before != null)
                before.getList("options", Document.class)
                        .forEach(o -> oldOptions.put(o.getString("id"), o));
            Map<String, String> replacements = new HashMap<>();
            List<Document> options = new ArrayList<>();
            Set<String> optionIds = new HashSet<>();
            for (var o : q.options()) {
                if (o == null || o.id() == null || !optionIds.add(o.id()))
                    throw bad("Each answer choice must have a distinct ID.");
                String optionId =
                        oldOptions.containsKey(o.id()) ? o.id() : UUID.randomUUID().toString();
                replacements.put(o.id(), optionId);
                options.add(
                        new Document("id", optionId)
                                .append("label", text(o.label(), 500, "Answer choice", !strict)));
            }
            String correct = replacements.get(q.correctOptionId());
            if (correct == null) throw bad("Select one correct answer for every question.");
            Document value =
                    new Document("id", id)
                            .append("prompt", text(q.prompt(), 1000, "Question", !strict))
                            .append("options", options)
                            .append("correct_option_id", correct);
            boolean changed =
                    before == null
                            || !Objects.equals(before.get("prompt"), value.get("prompt"))
                            || !Objects.equals(before.get("options"), options)
                            || !Objects.equals(before.get("correct_option_id"), correct);
            Date now = Date.from(clock.instant());
            value.append("created_at", before == null ? now : before.getDate("created_at"))
                    .append(
                            "created_by",
                            before == null ? author : integer(before, "created_by", author))
                    .append("modified_at", changed ? now : before.getDate("modified_at"))
                    .append(
                            "modified_by",
                            changed ? author : integer(before, "modified_by", author));
            if ((before != null && "AI_DRAFT".equals(before.getString("source"))) || (q.id()!=null && q.id().startsWith("ai-"))) {
                value.put("source","AI_DRAFT");
                value.put("status",strict?"APPROVED":"DRAFT");
            }
            result.add(value);
        }
        return result;
    }

    /**
     * Stores compact metadata so a module list does not load every answer key and bank question.
     */
    public Document metadata(Document config) {
        Document result = new Document(config);
        result.remove("fixed_questions");
        result.remove("bank_questions");
        return result;
    }

    public List<Document> fixed(Document config) {
        return config.getList("fixed_questions", Document.class, List.of());
    }

    public List<Document> bank(Document config) {
        return config.getList("bank_questions", Document.class, List.of());
    }

    /** Exact draft/published equality avoids marking a no-op draft save as changed. */
    public String status(Document root) {
        if (!root.containsKey("draft"))
            return root.getString("publication_status") == null
                    ? "Published"
                    : root.getString("publication_status");
        Document draft = root.get("draft", Document.class),
                published = root.get("published", Document.class);
        return published == null
                ? "Draft"
                : Objects.equals(draft, published) ? "Published" : "Draft changes";
    }

    /** Identity remains at the root; student settings come only from the published snapshot. */
    public Document published(Document root) {
        Document config = root.get("published", Document.class);
        if (config == null)
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "This assessment has not been published.");
        Document result = identify(root, config);
        result.put(
                "version",
                root.get("published_version", Number.class) == null
                        ? version(root)
                        : root.get("published_version", Number.class).longValue());
        return result;
    }

    public Document identify(Document root, Document config) {
        Document result = new Document(config);
        for (String key : List.of("_id", "assessment_id", "class_id", "module_id", "deleted_at"))
            if (root.containsKey(key)) result.put(key, root.get(key));
        result.put("version", version(root));
        result.put("publication_status", status(root));
        return result;
    }

    /**
     * Root metadata is updated in the same atomic document replacement as its draft/publication.
     */
    public void setDraft(Document root, Document config, boolean publish) {
        root.put("draft", config);
        root.put("draft_summary", metadata(config));
        if (publish) {
            Document snapshot = Document.parse(config.toJson());
            root.put("published", snapshot);
            root.put("published_summary", metadata(snapshot));
            root.put("published_version", version(root));
        } else if (!root.containsKey("published")) {
            root.put("published", null);
            root.put("published_summary", null);
        }
        root.put("publication_status", status(root));
    }

    private String text(String value, int max, String label, boolean blank) {
        String s = value == null ? "" : value.trim();
        if ((!blank && s.isEmpty()) || s.length() > max)
            throw bad(
                    label + " must contain " + (blank ? "at most " : "1–") + max + " characters.");
        return s;
    }

    private ResponseStatusException bad(String value) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, value);
    }
}
