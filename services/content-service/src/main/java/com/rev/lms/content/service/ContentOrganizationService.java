package com.rev.lms.content.service;

import com.mongodb.MongoException;
import com.rev.lms.content.dto.response.LessonEditorResponse;
import com.rev.lms.content.dto.response.ModuleEditorContext;
import com.rev.lms.content.dto.response.ModuleItemSummary;
import com.rev.lms.content.dto.response.ModuleSummary;
import com.rev.lms.content.repository.CourseReferenceRepository;
import com.rev.lms.content.repository.LessonCompletionRepository;
import com.rev.lms.content.repository.LessonMongoRepository;
import com.rev.lms.content.repository.ModuleMongoRepository;
import com.rev.lms.content.utils.LessonContentValidator;

import org.bson.Document;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Internal Content Service business operations. The future access-control layer
 * must build CourseContext from a verified course and authenticated manager,
 * never directly from an untrusted request body.
 */
@Service
public class ContentOrganizationService {

    public record CourseContext(int courseId, String courseStatus, int actorUserId) {}

    private static final Set<String> COURSE_STATUSES = Set.of("DRAFT", "PUBLISHED", "ARCHIVED");

    private final ModuleMongoRepository modules;
    private final LessonMongoRepository lessons;
    private final LessonCompletionRepository completions;
    private final CourseReferenceRepository courses;
    private final TransactionTemplate transactions;
    private final com.rev.lms.content.repository.ContentOutboxRepository outbox;

    public ContentOrganizationService(ModuleMongoRepository modules, LessonMongoRepository lessons,
                                      LessonCompletionRepository completions, CourseReferenceRepository courses,
                                      MongoTransactionManager transactionManager,
                                      com.rev.lms.content.repository.ContentOutboxRepository outbox) {
        this.modules = modules;
        this.lessons = lessons;
        this.completions = completions;
        this.courses = courses;
        this.transactions = new TransactionTemplate(transactionManager);
        this.outbox=outbox;
    }

    public ModuleSummary createModule(CourseContext context, String name) {
        String cleanName = moduleName(name);
        return inCourse(context, () -> {
            String id = UUID.randomUUID().toString();
            modules.insertModule(context.courseId(), id, cleanName, context.actorUserId());
            return requireModule(context.courseId(), id);
        });
    }

    public void renameModule(CourseContext context, String moduleId, String name) {
        requireUuid(moduleId);
        String cleanName = moduleName(name);
        inCourse(context, () -> {
            requireModule(context.courseId(), moduleId);
            modules.renameModule(context.courseId(), moduleId, cleanName);
            return null;
        });
    }

    public void deleteModule(CourseContext context, String moduleId) {
        requireUuid(moduleId);
        inCourse(context, () -> {
            int courseId = context.courseId();
            requireModule(courseId, moduleId);
            if (modules.hasModuleContent(courseId, moduleId) ||
                    lessons.hasActiveLessonContent(courseId, moduleId)) {
                throw conflict("Remove all lessons and assessments before deleting this module.");
            }
            modules.deleteEmptyModule(courseId, moduleId);
            modules.setModuleOrder(courseId, moduleIds(courseId));
            return null;
        });
    }

    public void reorderModules(CourseContext context, List<String> ids) {
        inCourse(context, () -> {
            int courseId = context.courseId();
            validateOrder(moduleIds(courseId), ids);
            modules.setModuleOrder(courseId, ids);
            return null;
        });
    }

    public void reorderItems(CourseContext context, String moduleId, List<String> ids) {
        requireUuid(moduleId);
        inCourse(context, () -> {
            int courseId = context.courseId();
            requireModule(courseId, moduleId);
            validateOrder(itemIds(items(courseId, moduleId)), ids);
            modules.setItemOrder(courseId, moduleId, ids);
            return null;
        });
    }

    public LessonEditorResponse createLesson(CourseContext context, String moduleId,
                                               Map<String, Object> content, boolean publish) {
        requireUuid(moduleId);
        Map<String, Object> clean = validatedContent(content);
        return inCourse(context, () -> {
            int courseId = context.courseId();
            ModuleSummary module = requireModule(courseId, moduleId);
            String lessonId = UUID.randomUUID().toString();
            Document lesson = lessons.insertLesson(courseId, moduleId, lessonId,
                    clean, publish, context.actorUserId());
            modules.insertLesson(courseId, moduleId, lessonId);
            if(publish && !completions.learnersWithProgress(courseId).isEmpty()) reconcileRequirements(courseId);
            return editorResponse(lesson, courseId, module);
        });
    }

    public LessonEditorResponse saveLesson(CourseContext context, String lessonId,
                                             Map<String, Object> content, boolean publish, long version) {
        requireUuid(lessonId);
        if (version < 1) throw badRequest("A valid lesson version is required.");
        Map<String, Object> clean = validatedContent(content);
        return inCourse(context, () -> {
            int courseId = context.courseId();
            ModuleSummary module = requireLessonModule(courseId, lessonId);
            boolean firstPublication=publish && lessons.findPublished(courseId,lessonId).isEmpty();
            Document saved = lessons.saveLesson(courseId, lessonId, version, clean,
                    publish, context.actorUserId());
            if(firstPublication && !completions.learnersWithProgress(courseId).isEmpty()) reconcileRequirements(courseId);
            return editorResponse(saved, courseId, module);
        });
    }

    public LessonEditorResponse loadEditor(CourseContext context, String lessonId) {
        requireContext(context);
        requireUuid(lessonId);
        ModuleSummary module = requireLessonModule(context.courseId(), lessonId);
        Document lesson = lessons.findEditable(context.courseId(), lessonId);
        if (lesson == null) throw missing("Lesson");
        return editorResponse(lesson, context.courseId(), module);
    }

    public ModuleEditorContext moduleContext(CourseContext context, String moduleId) {
        requireContext(context);
        requireUuid(moduleId);
        ModuleSummary module = requireModule(context.courseId(), moduleId);
        return new ModuleEditorContext(context.courseId(), module.id(), module.name());
    }

    public void moveLesson(CourseContext context, String lessonId, String sourceModuleId,
                           String targetModuleId, Integer targetIndex) {
        requireUuid(lessonId);
        requireUuid(sourceModuleId);
        requireUuid(targetModuleId);

        inCourse(context, () -> {
            int courseId = context.courseId();
            requireModule(courseId, sourceModuleId);
            requireModule(courseId, targetModuleId);

            String current = requireLessonModule(courseId, lessonId).id();
            if (!current.equals(sourceModuleId)) {
                throw conflict("This lesson moved. Reload before moving it again.");
            }

            List<ModuleItemSummary> source = new ArrayList<>(items(courseId, sourceModuleId));
            int from = -1;
            for (int index = 0; index < source.size(); index++) {
                if (lessonId.equals(source.get(index).lessonId())) {
                    from = index;
                    break;
                }
            }
            if (from < 0) throw missing("Lesson");

            boolean sameModule = sourceModuleId.equals(targetModuleId);
            List<ModuleItemSummary> target = sameModule ? source
                    : new ArrayList<>(items(courseId, targetModuleId));
            int requested = targetIndex == null ? target.size() : targetIndex;
            if (requested < 0 || requested > target.size()) {
                throw badRequest("Choose a valid destination position.");
            }

            ModuleItemSummary moving = source.remove(from);
            int position = sameModule && from < requested ? requested - 1 : requested;
            target.add(position, moving);

            if (!sameModule) {
                Document lesson = requireLessonDocument(courseId, lessonId);
                if (!sourceModuleId.equals(lesson.getString("module_id"))) {
                    throw conflict("Lesson location needs review.");
                }
                lessons.moveLesson(courseId, lessonId, lessonVersion(lesson),
                        targetModuleId, context.actorUserId());
                modules.moveLesson(courseId, lessonId, targetModuleId);
                modules.setItemOrder(courseId, sourceModuleId, itemIds(source));
            }
            modules.setItemOrder(courseId, targetModuleId, itemIds(target));
            return null;
        });
    }

    public void deleteLesson(CourseContext context, String lessonId) {
        requireUuid(lessonId);
        inCourse(context, () -> {
            int courseId = context.courseId();
            String moduleId = requireLessonModule(courseId, lessonId).id();
            Document lesson = requireLessonDocument(courseId, lessonId);
            boolean requirementsChanged=lessons.findPublished(courseId,lessonId).isPresent()
                    && !completions.learnersWithProgress(courseId).isEmpty();
            lessons.archiveLesson(courseId, lessonId, lessonVersion(lesson), context.actorUserId());
            modules.deleteLessonReference(courseId, lessonId);
            completions.deleteForLesson(courseId, lessonId);
            modules.setItemOrder(courseId, moduleId, itemIds(items(courseId, moduleId)));
            if(requirementsChanged) reconcileRequirements(courseId);
            return null;
        });
    }

    private <T> T inCourse(CourseContext context, Supplier<T> work) {
        requireContext(context);
        if ("ARCHIVED".equals(context.courseStatus())) {
            throw conflict("An archived course cannot be edited.");
        }
        try {
            return transactions.execute(transaction -> {
                courses.lockEditableCourse(context.courseId(), context.courseStatus());
                return work.get();
            });
        } catch (RuntimeException failure) {
            // Do not retry a complete transaction blindly after an uncertain
            // commit. Only known transient write conflicts become reload errors.
            for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                if (cause instanceof MongoException mongo &&
                        (mongo.getCode() == 112 || mongo.hasErrorLabel("TransientTransactionError"))) {
                    throw conflict("The content changed concurrently. Reload before continuing.");
                }
                if (cause.getCause() == cause) break;
            }
            throw failure;
        }
    }

    private void requireContext(CourseContext context) {
        if (context == null || context.courseId() < 1 || context.actorUserId() < 1
                || context.courseStatus() == null || !COURSE_STATUSES.contains(context.courseStatus())) {
            throw badRequest("A verified course and authenticated manager are required.");
        }
    }

    private List<String> moduleIds(int courseId) {
        return modules.findModules(courseId).stream().map(ModuleSummary::id).toList();
    }

    private List<ModuleItemSummary> items(int courseId, String moduleId) {
        return modules.findItems(courseId).stream().filter(item -> moduleId.equals(item.moduleId())).toList();
    }

    private List<String> itemIds(List<ModuleItemSummary> items) {
        return items.stream().map(ModuleItemSummary::id).toList();
    }

    private ModuleSummary requireModule(int courseId, String moduleId) {
        return modules.findModule(courseId, moduleId).orElseThrow(() -> missing("Module"));
    }

    private ModuleSummary requireLessonModule(int courseId, String lessonId) {
        return modules.findLessonModuleSummary(courseId, lessonId).orElseThrow(() -> missing("Lesson"));
    }

    private Document requireLessonDocument(int courseId, String lessonId) {
        Document lesson = lessons.findForChange(courseId, lessonId);
        if (lesson == null) throw missing("Lesson");
        return lesson;
    }

    private long lessonVersion(Document lesson) {
        Number value = lesson.get("version", Number.class);
        if (value == null || value.longValue() < 1) throw conflict("Stored lesson data needs review.");
        return value.longValue();
    }

    private LessonEditorResponse editorResponse(Document document, int courseId, ModuleSummary module) {
        Document draft = document.get("draft", Document.class);
        Document published = document.get("published", Document.class);
        if (draft == null) throw conflict("Stored lesson data needs review.");
        return new LessonEditorResponse(document.getString("_id"), module.id(), courseId,
                lessonVersion(document), new LinkedHashMap<>(draft),
                published == null ? null : new LinkedHashMap<>(published), module.name());
    }

    public com.rev.lms.content.repository.ModuleMongoRepository.ReferenceStatus assessmentReference(CourseContext context,int id) {
        return modules.assessmentReference(context.courseId(),id);
    }

    private void reconcileRequirements(int courseId) {
        var ids=modules.findItems(courseId).stream().filter(item->"lesson".equalsIgnoreCase(item.kind())&&item.lessonId()!=null)
                .map(ModuleItemSummary::lessonId).distinct().toList();
        var published=lessons.findPublishedTitles(courseId,ids);
        var required=ids.stream().filter(published::containsKey).toList();
        outbox.recordRequirements(courseId,completions.completedLearners(courseId,required));
    }

    private Map<String, Object> validatedContent(Map<String, Object> content) {
        try {
            return LessonContentValidator.validate(content);
        } catch (IllegalArgumentException error) {
            throw badRequest(error.getMessage());
        }
    }

    private String moduleName(String value) {
        if (value == null || value.isBlank() || value.trim().length() > 255) {
            throw badRequest("Enter a module name of 1 to 255 characters.");
        }
        return value.trim();
    }

    private void validateOrder(List<String> current, List<String> requested) {
        if (requested == null) throw badRequest("Supply the complete order.");
        requested.forEach(this::requireUuid);
        if (new HashSet<>(requested).size() != requested.size() ||
                !new HashSet<>(requested).equals(new HashSet<>(current))) {
            throw conflict("The content list changed. Reload before reordering it.");
        }
    }

    private void requireUuid(String value) {
        try {
            if (value == null || !UUID.fromString(value).toString().equalsIgnoreCase(value)) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException error) {
            throw badRequest("A valid UUID is required.");
        }
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private ResponseStatusException missing(String entity) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, entity + " not found in this course.");
    }
}
