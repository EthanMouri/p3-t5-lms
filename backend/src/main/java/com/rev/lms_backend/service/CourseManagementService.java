/** Coordinates real module organization and recoverable lesson deletion. */
package com.rev.lms_backend.service;

import com.rev.lms_backend.dto.response.ModuleItemSummary;
import com.rev.lms_backend.dto.response.ModuleSummary;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.LessonMongoRepository;
import com.rev.lms_backend.repository.ModuleSqlRepository;
import org.bson.Document;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.security.Principal;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/** SQL operations share a course lock; Mongo metadata changes have guarded compensation. */
@Service
public class CourseManagementService {
    private final CourseAccessService access;
    private final ModuleSqlRepository modules;
    private final LessonMongoRepository lessons;
    private final TransactionTemplate transactions;
    private static final java.util.logging.Logger LOG = java.util.logging.Logger.getLogger(CourseManagementService.class.getName());

    /** Receives existing stores and the SQL transaction manager. */
    public CourseManagementService(CourseAccessService access, ModuleSqlRepository modules,
                                    LessonMongoRepository lessons, PlatformTransactionManager manager) {
        this.access = access; this.modules = modules; this.lessons = lessons;
        transactions = new TransactionTemplate(manager);
    }

    /** Creates a UUID-based grouping object with no lesson-style content of its own. */
    public ModuleSummary createModule(Principal principal, int courseId, String name) {
        Users author = access.requireManager(principal, courseId);
        String cleanName = name(name);
        return inCourse(courseId, () -> {
            String id = UUID.randomUUID().toString();
            modules.insertModule(courseId, id, cleanName, author.getUserId());
            return module(courseId, id);
        });
    }

    /** Changes only a module's display name and keeps all UUID references intact. */
    public void renameModule(Principal principal, int courseId, String moduleId, String name) {
        access.requireManager(principal, courseId); uuid(moduleId); String clean = name(name);
        inCourse(courseId, () -> { module(courseId, moduleId); modules.renameModule(courseId, moduleId, clean); return null; });
    }

    /** Refuses deletion when SQL or Mongo still contains related lesson/assessment content. */
    public void deleteModule(Principal principal, int courseId, String moduleId) {
        access.requireManager(principal, courseId); uuid(moduleId);
        inCourse(courseId, () -> {
            module(courseId, moduleId);
            if (modules.hasModuleContent(courseId, moduleId) || lessons.hasActiveModuleContent(courseId, moduleId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Remove all lessons and assessments before deleting this module.");
            }
            modules.deleteEmptyModule(courseId, moduleId);
            modules.setModuleOrder(courseId, modules.findModules(courseId).stream().map(ModuleSummary::id).toList());
            return null;
        });
    }

    /** Accepts only a complete permutation so a stale reorder cannot lose content. */
    public void reorderModules(Principal principal, int courseId, List<String> ids) {
        access.requireManager(principal, courseId);
        inCourse(courseId, () -> {
            List<String> current = modules.findModules(courseId).stream().map(ModuleSummary::id).toList();
            order(current, ids); modules.setModuleOrder(courseId, ids); return null;
        });
    }

    /** Reorders mixed content within one module, without changing any owning feature's data. */
    public void reorderItems(Principal principal, int courseId, String moduleId, List<String> ids) {
        access.requireManager(principal, courseId); uuid(moduleId);
        inCourse(courseId, () -> {
            module(courseId, moduleId);
            List<String> current = items(courseId, moduleId).stream().map(ModuleItemSummary::id).toList();
            order(current, ids); modules.setItemOrder(courseId, moduleId, ids); return null;
        });
    }

    /** Moves an existing reference, preserves both snapshots, and keeps the Mongo location aligned. */
    public void moveLesson(Principal principal, int courseId, String lessonId, String sourceId, String targetId, Integer targetIndex) {
        Users author = access.requireManager(principal, courseId);
        uuid(lessonId); uuid(sourceId); uuid(targetId);
        AtomicReference<Document> changed = new AtomicReference<>();
        try {
            inCourse(courseId, () -> {
                module(courseId, sourceId); module(courseId, targetId);
                String current = modules.findLessonModule(courseId, lessonId).orElseThrow(() -> notFound("Lesson"));
                if (!current.equals(sourceId)) throw new ResponseStatusException(HttpStatus.CONFLICT, "This lesson moved. Reload before moving it again.");
                List<ModuleItemSummary> source = new ArrayList<>(items(courseId, sourceId));
                int from = -1;
                for (int index = 0; index < source.size(); index++) if (lessonId.equals(source.get(index).lessonId())) from = index;
                if (from < 0) throw notFound("Lesson");
                List<ModuleItemSummary> target = sourceId.equals(targetId) ? source : new ArrayList<>(items(courseId, targetId));
                int requested = targetIndex == null ? target.size() : targetIndex;
                if (requested < 0 || requested > target.size()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a valid destination position.");
                ModuleItemSummary moving = source.remove(from);
                int position = sourceId.equals(targetId) && from < requested ? requested - 1 : requested;
                target.add(position, moving);
                if (!sourceId.equals(targetId)) {
                    Document before = snapshot(courseId, lessonId);
                    lessons.moveLesson(courseId, lessonId, version(before), targetId, author.getUserId());
                    changed.set(before);
                    modules.moveLesson(courseId, lessonId, targetId);
                    modules.setItemOrder(courseId, sourceId, source.stream().map(ModuleItemSummary::id).toList());
                }
                modules.setItemOrder(courseId, targetId, target.stream().map(ModuleItemSummary::id).toList());
                return null;
            });
        } catch (RuntimeException error) {
            compensate(courseId, lessonId, changed.get(), error); throw error;
        }
    }

    /** Removes the SQL reference and archives the body rather than permanently destroying it. */
    public void deleteLesson(Principal principal, int courseId, String lessonId) {
        Users author = access.requireManager(principal, courseId); uuid(lessonId);
        AtomicReference<Document> changed = new AtomicReference<>();
        try {
            inCourse(courseId, () -> {
                String moduleId = modules.findLessonModule(courseId, lessonId).orElseThrow(() -> notFound("Lesson"));
                Document before = snapshot(courseId, lessonId);
                lessons.archiveLesson(courseId, lessonId, version(before), author.getUserId());
                changed.set(before);
                modules.deleteLessonReference(courseId, lessonId);
                modules.setItemOrder(courseId, moduleId, items(courseId, moduleId).stream().map(ModuleItemSummary::id).toList());
                return null;
            });
        } catch (RuntimeException error) {
            compensate(courseId, lessonId, changed.get(), error); throw error;
        }
    }

    /** Holds the course row while its SQL organization changes are committed. */
    private <T> T inCourse(int courseId, Supplier<T> work) {
        return transactions.execute(status -> { modules.lockCourse(courseId); return work.get(); });
    }
    /** Reads a module only within the requested course. */
    private ModuleSummary module(int courseId, String id) {
        return modules.findModule(courseId, id).orElseThrow(() -> notFound("Module"));
    }
    /** Selects one module's ordered references from the SQL result. */
    private List<ModuleItemSummary> items(int courseId, String id) {
        return modules.findItems(courseId).stream().filter(item -> id.equals(item.moduleId())).toList();
    }
    /** Gets recoverable data before an authorized metadata operation. */
    private Document snapshot(int courseId, String lessonId) {
        Document result = lessons.findForChange(courseId, lessonId);
        if (result == null) throw notFound("Lesson");
        return result;
    }
    /** Requires the current document version before a compare-and-set metadata write. */
    private long version(Document document) {
        Number value = document.get("version", Number.class);
        if (value == null || value.longValue() < 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "Stored lesson data needs review.");
        return value.longValue();
    }
    /** Restores our Mongo change after SQL failure without replacing a later real edit. */
    private void compensate(int courseId, String lessonId, Document before, RuntimeException original) {
        if (before == null) return;
        try {
            if (!lessons.restoreAfterSqlFailure(courseId, lessonId, version(before) + 1, before))
                LOG.severe("Lesson metadata needs reconciliation after a failed SQL operation: " + lessonId);
        } catch (RuntimeException restoration) {
            original.addSuppressed(restoration);
            LOG.severe("Lesson metadata restoration failed; retained document needs review: " + lessonId);
        }
    }
    /** Checks for missing/duplicate/foreign IDs before applying an order. */
    private void order(List<String> current, List<String> requested) {
        if (requested == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supply the complete order.");
        requested.forEach(this::uuid);
        if (new HashSet<>(requested).size() != requested.size() || !new HashSet<>(requested).equals(new HashSet<>(current)))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The content list changed. Reload before reordering it.");
    }
    /** Validates display text without deriving an ID from it. */
    private String name(String value) {
        if (value == null || value.isBlank() || value.trim().length() > 255)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a module name of 1 to 255 characters.");
        return value.trim();
    }
    /** Checks canonical UUID formatting for record identities. */
    private void uuid(String value) {
        try { if (value == null || !UUID.fromString(value).toString().equalsIgnoreCase(value)) throw new IllegalArgumentException(); }
        catch (IllegalArgumentException error) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid UUID is required."); }
    }
    /** Builds a course-scoped missing-record message. */
    private ResponseStatusException notFound(String kind) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, kind + " not found in this course.");
    }
}
