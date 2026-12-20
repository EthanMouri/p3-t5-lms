package com.rev.lms.content.service;

import com.mongodb.MongoException;
import com.rev.lms.content.dto.response.CourseProgressResponse;
import com.rev.lms.content.dto.response.LessonProgressResponse;
import com.rev.lms.content.dto.response.ModuleItemSummary;
import com.rev.lms.content.dto.response.ModuleSummary;
import com.rev.lms.content.repository.CourseReferenceRepository;
import com.rev.lms.content.repository.ContentOutboxRepository;
import com.rev.lms.content.repository.LessonCompletionRepository;
import com.rev.lms.content.repository.LessonMongoRepository;
import com.rev.lms.content.repository.ModuleMongoRepository;
import com.rev.lms.content.service.CourseAccessService.ReaderAccess;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/** Computes progress using the authenticated viewer and active, published lesson references. */
@Service
public class LessonCompletionService {
    private final CourseAccessService access;
    private final ModuleMongoRepository modules;
    private final LessonMongoRepository lessons;
    private final LessonCompletionRepository completion;
    private final CourseReferenceRepository courses;
    private final ContentOutboxRepository outbox;
    private final TransactionTemplate transactions;

    public LessonCompletionService(CourseAccessService access, ModuleMongoRepository modules,
                                   LessonMongoRepository lessons, LessonCompletionRepository completion,
                                   CourseReferenceRepository courses, MongoTransactionManager transactionManager,
                                   ContentOutboxRepository outbox) {
        this.access = access;
        this.modules = modules;
        this.lessons = lessons;
        this.completion = completion;
        this.courses = courses;
        this.outbox = outbox;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    /** Original private completion/taught flag, including an owning teacher or administrator. */
    public boolean set(Authentication authentication, int courseId, String lessonId, Boolean value) {
        ReaderAccess viewer = access.requireReader(authentication, courseId);
        return update(viewer, lessonId, value).completed();
    }

    /** Project 3 learner-only progress. The viewer ID comes from the validated JWT. */
    public LessonProgressResponse recordProgress(Authentication authentication, int courseId,
                                                  String lessonId, Boolean value) {
        ReaderAccess viewer = access.requireProgress(authentication, courseId);
        return update(viewer, lessonId, value);
    }

    public CourseProgressResponse courseProgress(Authentication authentication, int courseId) {
        ReaderAccess viewer = access.requireProgress(authentication, courseId);
        return runTransaction(() -> snapshot(courseId, viewer.userId()).response(courseId));
    }

    /** Serializes changes with module organization; no remote HTTP request runs inside this transaction. */
    private LessonProgressResponse update(ReaderAccess viewer, String lessonId, Boolean value) {
        ModuleContentService.requireUuid(lessonId);
        if (value == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose completed or not completed.");
        }
        if ("ARCHIVED".equals(viewer.course().courseStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An archived course cannot be changed.");
        }
        int courseId = viewer.course().classId();
        int userId = viewer.userId();
        return runTransaction(() -> {
            // Same course-scoped transaction write as lesson creation, moves and deletion.
            courses.lockEditableCourse(courseId, viewer.course().courseStatus());
            ProgressSnapshot before = snapshot(courseId, userId);
            if (!before.requiredIds().contains(lessonId)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Published lesson not found in this course.");
            }

            Set<String> completed = new LinkedHashSet<>(before.completedIds());
            boolean changed = completed.contains(lessonId) != value;
            if (changed) {
                // An identical retry must not change completed_at or the lesson completion audit fields.
                if (!completion.set(courseId, lessonId, userId, value)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Your lesson progress changed. Reload before continuing.");
                }
                if (value) completed.add(lessonId);
                else completed.remove(lessonId);
            }

            ProgressSnapshot after = new ProgressSnapshot(before.requiredIds(), completed);
            // Outbox rows and progress are committed together; Kafka is not called inside this transaction.
            // Managers' legacy "taught" flags are not learner progress.
            if (changed && value && !viewer.canManage()) {
                outbox.recordCompletion(courseId, userId, lessonId, after.completedIds().size(),
                        after.requiredIds().size(), !before.complete() && after.complete());
            }
            if (changed && !value && !viewer.canManage()) {
                outbox.recordReversal(courseId,userId,lessonId,after.completedIds().size(),
                        after.requiredIds().size(),before.complete() && !after.complete());
            }
            return new LessonProgressResponse(lessonId, courseId, value,
                    value ? "COMPLETED" : "NOT_STARTED", after.completedIds().size(),
                    after.requiredIds().size(), after.complete());
        });
    }

    private ProgressSnapshot snapshot(int courseId, int userId) {
        Set<String> moduleIds = modules.findModules(courseId).stream()
                .map(ModuleSummary::id).collect(Collectors.toSet());
        List<String> registered = modules.findItems(courseId).stream()
                .filter(item -> "lesson".equalsIgnoreCase(item.kind())
                        && item.lessonId() != null && moduleIds.contains(item.moduleId()))
                .map(ModuleItemSummary::lessonId).distinct().toList();
        if (registered.isEmpty()) return new ProgressSnapshot(List.of(), Set.of());

        // The original schema does not have an optional/required flag: all published
        // registered lessons count. Draft-only and archived lessons, and assessments, do not.
        Map<String, String> published = lessons.findPublishedTitles(courseId, registered);
        List<String> required = registered.stream().filter(published::containsKey).toList();
        Set<String> requiredSet = Set.copyOf(required);
        Set<String> done = completion.completed(courseId, userId).stream()
                .filter(requiredSet::contains).collect(Collectors.toSet());
        return new ProgressSnapshot(required, done);
    }

    private record ProgressSnapshot(List<String> requiredIds, Set<String> completedIds) {
        private boolean complete() {
            return !requiredIds.isEmpty() && completedIds.containsAll(requiredIds);
        }
        private CourseProgressResponse response(int courseId) {
            List<String> orderedCompleted = requiredIds.stream().filter(completedIds::contains).toList();
            return new CourseProgressResponse(courseId, orderedCompleted.size(), requiredIds.size(),
                    complete(), orderedCompleted);
        }
    }

    private <T> T runTransaction(Supplier<T> work) {
        try {
            return transactions.execute(status -> work.get());
        } catch (RuntimeException failure) {
            // A write conflict cannot silently turn into a second successful request.
            // Unknown commit outcomes are not blindly retried.
            for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                if (cause instanceof MongoException mongo &&
                        (mongo.getCode() == 112 || mongo.hasErrorLabel("TransientTransactionError"))) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Your course progress changed. Reload before continuing.");
                }
                if (cause.getCause() == cause) break;
            }
            throw failure;
        }
    }
}
