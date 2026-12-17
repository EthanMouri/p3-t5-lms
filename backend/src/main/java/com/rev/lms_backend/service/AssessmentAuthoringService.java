/**
 * Creates assessment-owned drafts/publications and preserves identities when organizing a course.
 */
package com.rev.lms_backend.service;

import static com.rev.lms_backend.utils.AssessmentDocuments.*;

import com.rev.lms_backend.dto.request.*;
import com.rev.lms_backend.dto.response.*;
import com.rev.lms_backend.model.AssessmentReference;
import com.rev.lms_backend.repository.*;

import org.bson.Document;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

@Service
public class AssessmentAuthoringService {
    private final CourseAccessService access;
    private final ModuleSqlRepository modules;
    private final AssessmentSqlRepository sql;
    private final AssessmentContentRepository content;
    private final AssessmentAttemptRepository attempts;
    private final TransactionTemplate transactions;
    private final Clock clock;
    private final AssessmentPublicationService publication;
    private static final java.util.logging.Logger LOG =
            java.util.logging.Logger.getLogger(AssessmentAuthoringService.class.getName());

    public AssessmentAuthoringService(
            CourseAccessService access,
            ModuleSqlRepository modules,
            AssessmentSqlRepository sql,
            AssessmentContentRepository content,
            AssessmentAttemptRepository attempts,
            PlatformTransactionManager manager,
            Clock clock,
            AssessmentPublicationService publication) {
        this.access = access;
        this.modules = modules;
        this.sql = sql;
        this.content = content;
        this.attempts = attempts;
        this.transactions = new TransactionTemplate(manager);
        this.clock = clock;
        this.publication = publication;
    }

    /**
     * A new assessment starts with its own empty fixed list and bank, never another assessment's
     * questions.
     */
    public AssessmentEditorResponse newEditor(Principal principal, int course, String module) {
        access.requireManager(principal, course);
        var parent = modules.findModule(course, module).orElseThrow(() -> missing("Module"));
        AssessmentSummary blank =
                new AssessmentSummary(
                        0,
                        course,
                        module,
                        "",
                        "",
                        clock.instant(),
                        clock.instant().plusSeconds(604800),
                        null,
                        3,
                        0,
                        3,
                        null,
                        null,
                        false,
                        false,
                        0,
                        "Draft");
        return new AssessmentEditorResponse(
                blank, parent.name(), List.of(), false, 0, List.of(), "Draft", false);
    }

    /** Only authorized managers receive the draft's correct answers and private question bank. */
    public AssessmentEditorResponse editor(Principal principal, int id) {
        var ref = reference(id);
        access.requireManager(principal, ref.courseId());
        if (ref.archived()) throw missing("Active assessment");
        Document root = stored(id), draft = root.get("draft", Document.class);
        return new AssessmentEditorResponse(
                summary(root),
                modules.findModule(ref.courseId(), ref.moduleId())
                        .map(ModuleSummary::name)
                        .orElse("Module"),
                publication.fixed(draft).stream()
                        .map(com.rev.lms_backend.utils.AssessmentDocuments::bankQuestion)
                        .toList(),
                Boolean.TRUE.equals(draft.getBoolean("bank_enabled")),
                integer(draft, "bank_draw_count", 0),
                publication.bank(draft).stream()
                        .map(com.rev.lms_backend.utils.AssessmentDocuments::bankQuestion)
                        .toList(),
                publication.status(root),
                root.get("published") != null);
    }

    /**
     * SQL identity and root audit values are server-generated. Unpublished drafts stay hidden from
     * students.
     */
    public AssessmentSummary create(
            Principal principal, int course, String module, AssessmentSaveRequest input) {
        int author = access.requireManager(principal, course).getUserId();
        Document config = publication.configure(input, null, author);
        AtomicReference<String> inserted = new AtomicReference<>();
        try {
            return inCourse(
                    course,
                    () -> {
                        modules.findModule(course, module).orElseThrow(() -> missing("Module"));
                        int id =
                                sql.insert(
                                        course,
                                        module,
                                        config.getString("assessment_name"),
                                        config.getString("description"),
                                        author);
                        Date now = Date.from(clock.instant());
                        Document root =
                                new Document("_id", UUID.randomUUID().toString())
                                        .append("assessment_id", id)
                                        .append("class_id", course)
                                        .append("module_id", module)
                                        .append("version", 1)
                                        .append("created_at", now)
                                        .append("created_by", author)
                                        .append("modified_at", now)
                                        .append("modified_by", author);
                        publication.setDraft(root, config, Boolean.TRUE.equals(input.publish()));
                        content.insert(root);
                        inserted.set(root.getString("_id"));
                        return summary(root);
                    });
        } catch (RuntimeException failure) {
            if (inserted.get() != null)
                try {
                    content.removeUncommitted(inserted.get());
                } catch (RuntimeException cleanup) {
                    failure.addSuppressed(cleanup);
                    LOG.severe("Uncommitted assessment requires cleanup: " + inserted.get());
                }
            throw failure;
        }
    }

    /**
     * A draft save never changes student settings. Publishing replaces only the future-attempt
     * snapshot.
     */
    public AssessmentSummary update(Principal principal, int id, AssessmentSaveRequest input) {
        var ref = reference(id);
        int author = access.requireManager(principal, ref.courseId()).getUserId();
        if (input.version() == null || input.version() < 1)
            throw bad("Reload the assessment before saving.");
        AtomicReference<Document> before = new AtomicReference<>();
        try {
            return inCourse(
                    ref.courseId(),
                    () -> {
                        if (reference(id).archived()) throw missing("Active assessment");
                        Document root = stored(id);
                        if (version(root) != input.version()) throw changed();
                        Document config =
                                publication.configure(
                                        input, root.get("draft", Document.class), author);
                        Document published = root.get("published", Document.class);
                        boolean publish = Boolean.TRUE.equals(input.publish());
                        boolean scheduleChanges =
                                published != null
                                        && (!Objects.equals(
                                                        instant(published, "start_at"),
                                                        input.startAt())
                                                || !Objects.equals(
                                                        instant(published, "due_by"), input.dueAt())
                                                || !Objects.equals(
                                                        published.get("time_limit_minutes"),
                                                        input.timeLimitMinutes()));
                        if (publish
                                && scheduleChanges
                                && attempts.forAssessment(id).stream()
                                        .anyMatch(a -> "IN_PROGRESS".equals(a.getString("status"))))
                            throw new ResponseStatusException(
                                    HttpStatus.CONFLICT,
                                    "Students are taking this assessment. Publish changed dates or"
                                        + " time limits after active attempts finish; you can still"
                                        + " save a draft.");
                        Document next = new Document(root);
                        next.put("version", version(root) + 1);
                        publication.setDraft(next, config, publish);
                        next.put("modified_at", Date.from(clock.instant()));
                        next.put("modified_by", author);
                        if (!content.replace(id, version(root), next)) throw changed();
                        before.set(root);
                        Document visible = next.get("published", Document.class);
                        if (visible == null) visible = config;
                        sql.update(
                                id,
                                visible.getString("assessment_name"),
                                visible.getString("description"),
                                author);
                        return summary(next);
                    });
        } catch (RuntimeException failure) {
            restore(id, before.get(), failure);
            throw failure;
        }
    }

    /** An active student is never silently deprived of an assessment that is in progress. */
    public void delete(Principal principal, int id) {
        AssessmentReference ref = reference(id);
        int author = access.requireManager(principal, ref.courseId()).getUserId();
        AtomicReference<Document> before = new AtomicReference<>();
        try {
            inCourse(
                    ref.courseId(),
                    () -> {
                        if (reference(id).archived()) return null;
                        if (attempts.forAssessment(id).stream()
                                .anyMatch(a -> "IN_PROGRESS".equals(a.getString("status"))))
                            throw new ResponseStatusException(
                                    HttpStatus.CONFLICT,
                                    "A student is currently taking this assessment. Wait for active"
                                            + " attempts to finish before deleting it.");
                        Document old = stored(id), next = new Document(old);
                        Date now = Date.from(clock.instant());
                        next.put("deleted_at", now);
                        next.put("deleted_by", author);
                        next.put("modified_at", now);
                        next.put("modified_by", author);
                        next.put("version", version(old) + 1);
                        if (!content.replace(id, version(old), next)) throw changed();
                        before.set(old);
                        sql.archive(id, author);
                        modules.setItemOrder(
                                ref.courseId(),
                                ref.moduleId(),
                                modules.findItems(ref.courseId()).stream()
                                        .filter(i -> i.moduleId().equals(ref.moduleId()))
                                        .map(ModuleItemSummary::id)
                                        .toList());
                        return null;
                    });
        } catch (RuntimeException failure) {
            restore(id, before.get(), failure);
            throw failure;
        }
    }

    /** Moves the same assessment and row IDs, including between modules of the same course. */
    public void move(Principal principal, int id, AssessmentMoveRequest input) {
        AssessmentReference ref = reference(id);
        int author = access.requireManager(principal, ref.courseId()).getUserId();
        AtomicReference<Document> before = new AtomicReference<>();
        try {
            inCourse(
                    ref.courseId(),
                    () -> {
                        AssessmentReference current = reference(id);
                        if (current.archived()) throw missing("Active assessment");
                        if (!current.moduleId().equals(input.sourceModuleId())) throw changed();
                        modules.findModule(ref.courseId(), input.targetModuleId())
                                .orElseThrow(() -> missing("Destination module"));
                        List<ModuleItemSummary> all = modules.findItems(ref.courseId());
                        List<ModuleItemSummary> source =
                                new ArrayList<>(
                                        all.stream()
                                                .filter(
                                                        i ->
                                                                i.moduleId()
                                                                        .equals(current.moduleId()))
                                                .toList());
                        int from = -1;
                        for (int i = 0; i < source.size(); i++)
                            if (Objects.equals(source.get(i).assessmentId(), id)) from = i;
                        if (from < 0) throw missing("Assessment reference");
                        boolean same = current.moduleId().equals(input.targetModuleId());
                        List<ModuleItemSummary> target =
                                same
                                        ? source
                                        : new ArrayList<>(
                                                all.stream()
                                                        .filter(
                                                                i ->
                                                                        i.moduleId()
                                                                                .equals(
                                                                                        input
                                                                                                .targetModuleId()))
                                                        .toList());
                        int requested =
                                input.targetIndex() == null ? target.size() : input.targetIndex();
                        if (requested < 0 || requested > target.size())
                            throw bad("Choose a valid destination position.");
                        ModuleItemSummary moving = source.remove(from);
                        target.add(same && from < requested ? requested - 1 : requested, moving);
                        if (!same) {
                            Document old = stored(id), next = new Document(old);
                            next.put("module_id", input.targetModuleId());
                            next.put("modified_at", Date.from(clock.instant()));
                            next.put("modified_by", author);
                            next.put("version", version(old) + 1);
                            if (!content.replace(id, version(old), next)) throw changed();
                            before.set(old);
                            sql.move(id, input.targetModuleId(), author);
                            modules.setItemOrder(
                                    ref.courseId(),
                                    current.moduleId(),
                                    source.stream().map(ModuleItemSummary::id).toList());
                        }
                        modules.setItemOrder(
                                ref.courseId(),
                                input.targetModuleId(),
                                target.stream().map(ModuleItemSummary::id).toList());
                        return null;
                    });
        } catch (RuntimeException failure) {
            restore(id, before.get(), failure);
            throw failure;
        }
    }

    /**
     * Draft metadata supplies editor labels while student readers use the published configuration.
     */
    public AssessmentSummary summary(Document root) {
        Document config =
                root.containsKey("draft")
                        ? publication.identify(root, root.get("draft", Document.class))
                        : root;
        return new AssessmentSummary(
                integer(config, "assessment_id", 0),
                integer(config, "class_id", 0),
                config.getString("module_id"),
                config.getString("assessment_name"),
                config.getString("description"),
                instant(config, "start_at"),
                instant(config, "due_by"),
                (Integer) config.get("time_limit_minutes"),
                integer(config, "max_attempts", 3),
                integer(config, "question_count", 0),
                integer(config, "max_attempts", 3),
                null,
                null,
                false,
                config.get("deleted_at") != null,
                version(config),
                config.getString("publication_status"));
    }

    public AssessmentReference reference(int id) {
        return sql.find(id).orElseThrow(() -> missing("Assessment"));
    }

    public Document stored(int id) {
        Document value = content.find(id);
        if (value == null) throw missing("Assessment content");
        return value;
    }

    /** Safe published configuration for attempts; all root identity checks still come from SQL. */
    public Document published(int id) {
        return publication.published(stored(id));
    }

    private <T> T inCourse(int course, Supplier<T> work) {
        return transactions.execute(
                status -> {
                    modules.lockCourse(course);
                    return work.get();
                });
    }

    private void restore(int id, Document before, RuntimeException original) {
        if (before == null) return;
        try {
            if (!content.restore(id, version(before) + 1, before))
                LOG.severe("Assessment metadata requires reconciliation: " + id);
        } catch (RuntimeException failure) {
            original.addSuppressed(failure);
            LOG.severe("Assessment restoration failed: " + id);
        }
    }

    private ResponseStatusException bad(String text) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, text);
    }

    private ResponseStatusException changed() {
        return new ResponseStatusException(
                HttpStatus.CONFLICT, "This assessment changed. Reload before saving or moving it.");
    }

    private ResponseStatusException missing(String name) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, name + " not found.");
    }
}
