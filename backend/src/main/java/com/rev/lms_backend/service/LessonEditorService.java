/** Coordinates authorized lesson creation, draft edits, and publishing. */
package com.rev.lms_backend.service;
import com.rev.lms_backend.dto.response.LessonEditorResponse;
import com.rev.lms_backend.dto.response.ModuleSummary;
import com.rev.lms_backend.dto.response.ModuleEditorContext;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.LessonMongoRepository;
import com.rev.lms_backend.repository.ModuleSqlRepository;
import com.rev.lms_backend.utils.LessonContentValidator;
import org.bson.Document;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.security.Principal;
import java.util.*;

/** SQL membership and Mongo content are separate stores, not one cross-database transaction. */
@Service
public class LessonEditorService {
    private final CourseAccessService access;
    private final ModuleSqlRepository modules;
    private final LessonMongoRepository lessons;
    private final TransactionTemplate transactions;

    /** Reuses existing SQL transaction management without changing dependency versions. */
    public LessonEditorService(CourseAccessService access, ModuleSqlRepository modules,
                               LessonMongoRepository lessons, PlatformTransactionManager transactionManager) {
        this.access = access; this.modules = modules; this.lessons = lessons;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    /** Returns both snapshots only after permission and SQL membership checks. */
    public LessonEditorResponse load(Principal principal, int courseId, String lessonId) {
        access.requireManager(principal, courseId);
        requireUuid(lessonId);
        ModuleSummary module = modules.findLessonModuleSummary(courseId, lessonId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found in this course."));
        Document document = lessons.findEditable(courseId, lessonId);
        if (document == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found.");
        return response(document, courseId, module);
    }

    /** Generates fresh identities and returns success only after SQL registration commits. */
    public LessonEditorResponse create(Principal principal, int courseId, String moduleId,
                                        Map<String, Object> content, boolean publish) {
        Users author = access.requireManager(principal, courseId);
        requireUuid(moduleId);
        Map<String, Object> clean = validate(content);
        String lessonId = UUID.randomUUID().toString();
        return transactions.execute(status -> {
            modules.lockCourse(courseId);
            modules.lockModule(courseId, moduleId);
            ModuleSummary module = modules.findModule(courseId, moduleId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Module not found."));
            modules.insertLesson(courseId, moduleId, lessonId);
            // Mongo failures throw and roll back the uncommitted SQL reference.
            // If the later SQL commit fails, an orphan Mongo document can remain;
            // reads require SQL membership, so that document is never exposed.
            Document created = lessons.insertLesson(courseId, moduleId, lessonId, clean, publish, author.getUserId());
            return response(created, courseId, module);
        });
    }

    /** Saves a draft or publishes it using an atomic Mongo version check and server audit values. */
    public LessonEditorResponse save(Principal principal, int courseId, String lessonId,
                                      Map<String, Object> content, boolean publish, long version) {
        Users author = access.requireManager(principal, courseId);
        requireUuid(lessonId);
        if (version < 1) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid lesson version is required.");
        Map<String, Object> clean = validate(content);
        return transactions.execute(status -> {
            modules.lockCourse(courseId);
            ModuleSummary module = modules.findLessonModuleSummary(courseId, lessonId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found in this course."));
            Document saved = lessons.saveLesson(courseId, lessonId, version, clean, publish, author.getUserId());
            return response(saved, courseId, module);
        });
    }

    /** Loads only the selected module context for a new lesson editor. */
    public ModuleEditorContext moduleContext(Principal principal, int courseId, String moduleId) {
        access.requireManager(principal, courseId); requireUuid(moduleId);
        ModuleSummary module = modules.findModule(courseId, moduleId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Module not found in this course."));
        return new ModuleEditorContext(courseId, module.id(), module.name());
    }

    /** Converts a validation failure to an HTTP 400 without changing any stored data. */
    private Map<String, Object> validate(Map<String, Object> content) {
        try { return LessonContentValidator.validate(content); }
        catch (IllegalArgumentException error) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, error.getMessage()); }
    }

    /** Shapes an editor response while keeping BSON audit fields under server control. */
    private LessonEditorResponse response(Document document, int courseId, ModuleSummary module) {
        Number version = document.get("version", Number.class);
        Document draft = document.get("draft", Document.class);
        if (version == null || draft == null) throw new ResponseStatusException(HttpStatus.CONFLICT, "Stored lesson data needs review.");
        Document published = document.get("published", Document.class);
        return new LessonEditorResponse(document.getString("_id"), module.id(), courseId, version.longValue(),
            new LinkedHashMap<>(draft), published == null ? null : new LinkedHashMap<>(published), module.name());
    }

    /** Rejects name-based or abbreviated identifiers in course/module routes. */
    private void requireUuid(String value) {
        try {
            if (value == null || !UUID.fromString(value).toString().equalsIgnoreCase(value)) throw new IllegalArgumentException();
        } catch (IllegalArgumentException error) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid UUID is required."); }
    }
}
