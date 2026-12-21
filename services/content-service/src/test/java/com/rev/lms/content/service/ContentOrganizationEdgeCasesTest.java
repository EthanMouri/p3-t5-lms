package com.rev.lms.content.service;

import com.mongodb.MongoException;
import com.rev.lms.content.dto.response.ModuleItemSummary;
import com.rev.lms.content.dto.response.ModuleSummary;
import com.rev.lms.content.repository.CourseReferenceRepository;
import com.rev.lms.content.repository.LessonCompletionRepository;
import com.rev.lms.content.repository.LessonMongoRepository;
import com.rev.lms.content.repository.ModuleMongoRepository;
import com.rev.lms.content.service.ContentOrganizationService.CourseContext;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ContentOrganizationEdgeCasesTest {
    private static final int COURSE = 25;
    private static final int TEACHER = 8;
    private static final String SOURCE = UUID.randomUUID().toString();
    private static final String TARGET = UUID.randomUUID().toString();
    private static final String LESSON = UUID.randomUUID().toString();
    private static final String OTHER = UUID.randomUUID().toString();
    private static final String ITEM = UUID.randomUUID().toString();
    private static final String SECOND_ITEM = UUID.randomUUID().toString();
    private final CourseContext context = new CourseContext(COURSE, "PUBLISHED", TEACHER);
    private final ModuleMongoRepository modules = mock(ModuleMongoRepository.class);
    private final LessonMongoRepository lessons = mock(LessonMongoRepository.class);
    private final LessonCompletionRepository completions = mock(LessonCompletionRepository.class);
    private final CourseReferenceRepository courses = mock(CourseReferenceRepository.class);
    private final MongoTransactionManager manager = mock(MongoTransactionManager.class);
    private ContentOrganizationService service;
    private final ModuleSummary source = new ModuleSummary(SOURCE, "Source", 0, List.of());
    private final ModuleSummary target = new ModuleSummary(TARGET, "Target", 1, List.of());

    @BeforeEach void setup() {
        when(manager.getTransaction(any())).thenAnswer(call -> new SimpleTransactionStatus());
        service = new ContentOrganizationService(modules, lessons, completions, courses, manager, org.mockito.Mockito.mock(com.rev.lms.content.repository.ContentOutboxRepository.class));
        when(modules.findModule(COURSE, SOURCE)).thenReturn(Optional.of(source));
        when(modules.findModule(COURSE, TARGET)).thenReturn(Optional.of(target));
        when(modules.findLessonModuleSummary(COURSE, LESSON)).thenReturn(Optional.of(source));
        when(modules.findItems(COURSE)).thenReturn(List.of(item(ITEM, SOURCE, LESSON)));
    }

    private ModuleItemSummary item(String id, String module, String lesson) {
        return new ModuleItemSummary(id, module, "LESSON", lesson, null, 0, "Lesson", "", null);
    }

    private static void status(HttpStatus expected, Runnable call) {
        assertEquals(expected, assertThrows(ResponseStatusException.class, call::run).getStatusCode());
    }

    @Test void invalidVerifiedCourseContextNeverReachesRepository() {
        for (CourseContext invalid : new CourseContext[]{null,
                new CourseContext(0, "PUBLISHED", TEACHER), new CourseContext(COURSE, "PUBLISHED", 0),
                new CourseContext(COURSE, null, TEACHER), new CourseContext(COURSE, "UNKNOWN", TEACHER)}) {
            status(HttpStatus.BAD_REQUEST, () -> service.moduleContext(invalid, SOURCE));
        }
        verifyNoInteractions(manager, courses);
    }

    @Test void rejectsInvalidNamesIdsAndVersions() {
        for (String name : new String[]{null, "", "x".repeat(256)}) {
            status(HttpStatus.BAD_REQUEST, () -> service.createModule(context, name));
        }
        for (String id : new String[]{null, "invalid", "1-1-1-1-1"}) {
            status(HttpStatus.BAD_REQUEST, () -> service.moduleContext(context, id));
        }
        status(HttpStatus.BAD_REQUEST, () -> service.saveLesson(context, LESSON, Map.of(), true, 0));
        verifyNoInteractions(manager, courses);
    }

    @Test void emptyModuleWithOrphanedLessonCannotBeDeleted() {
        when(modules.hasModuleContent(COURSE, SOURCE)).thenReturn(false);
        when(lessons.hasActiveLessonContent(COURSE, SOURCE)).thenReturn(true);
        status(HttpStatus.CONFLICT, () -> service.deleteModule(context, SOURCE));
        verify(modules, never()).deleteEmptyModule(anyInt(), anyString());
    }

    @Test void editorAndDeletionHandleMissingAndCorruptStoredDocuments() {
        when(lessons.findEditable(COURSE, LESSON)).thenReturn(null,
                new Document("_id", LESSON).append("version", 1),
                new Document("_id", LESSON).append("draft", new Document("name", "Draft")),
                new Document("_id", LESSON).append("version", 0).append("draft", new Document("name", "Draft")));
        status(HttpStatus.NOT_FOUND, () -> service.loadEditor(context, LESSON));
        for (int i = 0; i < 3; i++) status(HttpStatus.CONFLICT, () -> service.loadEditor(context, LESSON));
        when(lessons.findForChange(COURSE, LESSON)).thenReturn(null);
        status(HttpStatus.NOT_FOUND, () -> service.deleteLesson(context, LESSON));
        verify(lessons, never()).archiveLesson(anyInt(), anyString(), anyLong(), anyInt());
    }

    @Test void detectsMissingItemAndInvalidDestinationPositions() {
        when(modules.findItems(COURSE)).thenReturn(List.of(item(SECOND_ITEM, SOURCE, OTHER)));
        status(HttpStatus.NOT_FOUND, () -> service.moveLesson(context, LESSON, SOURCE, TARGET, 0));
        when(modules.findItems(COURSE)).thenReturn(List.of(item(ITEM, SOURCE, LESSON)));
        status(HttpStatus.BAD_REQUEST, () -> service.moveLesson(context, LESSON, SOURCE, TARGET, -1));
        status(HttpStatus.BAD_REQUEST, () -> service.moveLesson(context, LESSON, SOURCE, TARGET, 1));
        verify(modules, never()).moveLesson(anyInt(), anyString(), anyString());
    }

    @Test void movesToDefaultEndAndEarlierPositionWithinSameModule() {
        when(modules.findItems(COURSE)).thenReturn(List.of(item(SECOND_ITEM, SOURCE, OTHER), item(ITEM, SOURCE, LESSON)));
        service.moveLesson(context, LESSON, SOURCE, SOURCE, 0);
        verify(modules).setItemOrder(COURSE, SOURCE, List.of(ITEM, SECOND_ITEM));
        service.moveLesson(context, LESSON, SOURCE, SOURCE, null);
        verify(modules).setItemOrder(COURSE, SOURCE, List.of(SECOND_ITEM, ITEM));
        verify(lessons, never()).moveLesson(anyInt(), anyString(), anyLong(), anyString(), anyInt());
    }

    @Test void detectsMismatchedStoredModuleBeforeCrossModuleMove() {
        when(lessons.findForChange(COURSE, LESSON)).thenReturn(new Document("_id", LESSON)
                .append("module_id", TARGET).append("version", 1));
        status(HttpStatus.CONFLICT, () -> service.moveLesson(context, LESSON, SOURCE, TARGET, null));
        verify(modules, never()).moveLesson(anyInt(), anyString(), anyString());
    }

    @Test void translatesOnlyKnownMongoConcurrencyFailures() {
        MongoException writeConflict = new MongoException(112, "write conflict");
        MongoException transientFailure = new MongoException(251, "transaction aborted");
        transientFailure.addLabel("TransientTransactionError");
        MongoException unrelated = new MongoException(999, "unrelated failure");
        doThrow(new RuntimeException(writeConflict), transientFailure, unrelated)
                .when(courses).lockEditableCourse(COURSE, "PUBLISHED");
        status(HttpStatus.CONFLICT, () -> service.createModule(context, "Example"));
        status(HttpStatus.CONFLICT, () -> service.createModule(context, "Example"));
        assertSame(unrelated, assertThrows(MongoException.class, () -> service.createModule(context, "Example")));
        verify(modules, never()).insertModule(anyInt(), anyString(), anyString(), anyInt());
    }

    @Test void publishedRequirementChangesRecalculateOnlyPublishedLessonIds(){
        var outbox=mock(com.rev.lms.content.repository.ContentOutboxRepository.class);
        service=new ContentOrganizationService(modules,lessons,completions,courses,manager,outbox);
        when(completions.learnersWithProgress(COURSE)).thenReturn(List.of(31));
        when(lessons.findForChange(COURSE,LESSON)).thenReturn(new Document("_id",LESSON).append("version",1));
        when(lessons.findPublished(COURSE,LESSON)).thenReturn(Optional.of(Map.of("name","Published")));
        when(modules.findItems(COURSE)).thenReturn(List.of(item(ITEM,SOURCE,LESSON),item(SECOND_ITEM,SOURCE,OTHER),
                item(UUID.randomUUID().toString(),SOURCE,null),
                new ModuleItemSummary(UUID.randomUUID().toString(),SOURCE,"assessment",null,7,2,"","",null)));
        when(lessons.findPublishedTitles(eq(COURSE),anyList())).thenReturn(Map.of(OTHER,"Remaining"));
        when(completions.completedLearners(eq(COURSE),eq(List.of(OTHER)))).thenReturn(List.of(31));
        service.deleteLesson(context,LESSON);
        verify(outbox).recordRequirements(COURSE,List.of(31));
        var ref=new ModuleMongoRepository.ReferenceStatus(3,true,SOURCE);
        when(modules.assessmentReference(COURSE,7)).thenReturn(ref);
        assertEquals(ref,service.assessmentReference(context,7));
    }

}
