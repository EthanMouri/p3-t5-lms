package com.rev.lms.content.service;

import com.mongodb.MongoException;
import com.rev.lms.content.client.CourseServiceClient.CourseDetails;
import com.rev.lms.content.dto.response.ModuleItemSummary;
import com.rev.lms.content.dto.response.ModuleSummary;
import com.rev.lms.content.repository.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class LessonProgressEdgeCasesTest {
    private static final int COURSE=25, USER=12;
    private static final String MODULE=UUID.randomUUID().toString(), LESSON=UUID.randomUUID().toString();
    private final CourseAccessService access=mock(CourseAccessService.class);
    private final ModuleMongoRepository modules=mock(ModuleMongoRepository.class);
    private final LessonMongoRepository lessons=mock(LessonMongoRepository.class);
    private final LessonCompletionRepository completion=mock(LessonCompletionRepository.class);
    private final CourseReferenceRepository courses=mock(CourseReferenceRepository.class);
    private final ContentOutboxRepository outbox=mock(ContentOutboxRepository.class);
    private final MongoTransactionManager manager=mock(MongoTransactionManager.class);
    private final Authentication auth=mock(Authentication.class);
    private LessonCompletionService service;

    @BeforeEach void setup() {
        when(manager.getTransaction(any())).thenAnswer(call->new SimpleTransactionStatus());
        service=new LessonCompletionService(access,modules,lessons,completion,courses,manager,outbox);
        var viewer=new CourseAccessService.ReaderAccess(new CourseDetails(COURSE,"Course",8,"PUBLISHED"),USER,false);
        when(access.requireProgress(auth,COURSE)).thenReturn(viewer);
        when(access.requireReader(auth,COURSE)).thenReturn(viewer);
        when(modules.findModules(COURSE)).thenReturn(List.of(new ModuleSummary(MODULE,"Module",0,List.of())));
        when(modules.findItems(COURSE)).thenReturn(List.of(item(MODULE,"LESSON",LESSON)));
        when(lessons.findPublishedTitles(eq(COURSE),anyList())).thenReturn(Map.of(LESSON,"Lesson"));
        when(completion.completed(COURSE,USER)).thenReturn(List.of());
    }

    private static ModuleItemSummary item(String module,String kind,String lesson) {
        return new ModuleItemSummary(UUID.randomUUID().toString(),module,kind,lesson,null,0,"","",null);
    }

    private void status(HttpStatus expected,Runnable work) {
        assertEquals(expected,assertThrows(ResponseStatusException.class,work::run).getStatusCode());
    }

    @Test void failedCompareAndSetDoesNotPublishEvents() {
        when(completion.set(COURSE,LESSON,USER,true)).thenReturn(false);
        status(HttpStatus.CONFLICT,()->service.recordProgress(auth,COURSE,LESSON,true));
        verifyNoInteractions(outbox);
    }

    @Test void ignoresMissingLessonIdsAndMissingParentModulesInProgress() {
        when(modules.findItems(COURSE)).thenReturn(List.of(item(MODULE,"LESSON",null),
                item("absent-module","LESSON",LESSON),item(MODULE,"ASSESSMENT",null)));
        var progress=service.courseProgress(auth,COURSE);
        assertEquals(0,progress.totalLessons());
        assertFalse(progress.courseCompleted());
        status(HttpStatus.NOT_FOUND,()->service.recordProgress(auth,COURSE,LESSON,true));
        verifyNoInteractions(outbox);
    }

    @Test void ignoresCompletionForUnpublishedLessonsAndSupportsIncompleteCourse() {
        String other=UUID.randomUUID().toString();
        when(modules.findItems(COURSE)).thenReturn(List.of(item(MODULE,"LESSON",LESSON),item(MODULE,"LESSON",other)));
        when(lessons.findPublishedTitles(eq(COURSE),anyList())).thenReturn(Map.of(LESSON,"Lesson"));
        when(completion.completed(COURSE,USER)).thenReturn(List.of(other));
        var progress=service.courseProgress(auth,COURSE);
        assertEquals(1,progress.totalLessons());
        assertEquals(0,progress.completedLessons());
        assertFalse(progress.courseCompleted());
    }

    @Test void translatesConcurrencyFailuresWithoutSwallowingOtherErrors() {
        MongoException writeConflict=new MongoException(112,"write conflict");
        MongoException transientFailure=new MongoException(251,"transaction aborted");
        transientFailure.addLabel("TransientTransactionError");
        MongoException unrelated=new MongoException(999,"unrelated");
        doThrow(new RuntimeException(writeConflict),transientFailure,unrelated)
                .when(courses).lockEditableCourse(COURSE,"PUBLISHED");
        status(HttpStatus.CONFLICT,()->service.recordProgress(auth,COURSE,LESSON,true));
        status(HttpStatus.CONFLICT,()->service.recordProgress(auth,COURSE,LESSON,true));
        assertSame(unrelated,assertThrows(MongoException.class,()->service.recordProgress(auth,COURSE,LESSON,true)));
        verifyNoInteractions(outbox);
    }

    @Test void reversalReopensCompletedCourseButPartialReversalDoesNot(){
        String other=UUID.randomUUID().toString();
        when(modules.findItems(COURSE)).thenReturn(List.of(item(MODULE,"LESSON",LESSON),item(MODULE,"LESSON",other)));
        when(lessons.findPublishedTitles(eq(COURSE),anyList())).thenReturn(Map.of(LESSON,"Lesson",other,"Other"));
        when(completion.completed(COURSE,USER)).thenReturn(List.of(LESSON,other),List.of(LESSON));
        when(completion.set(COURSE,LESSON,USER,false)).thenReturn(true);
        service.recordProgress(auth,COURSE,LESSON,false);
        verify(outbox).recordReversal(COURSE,USER,LESSON,1,2,true);
        service.recordProgress(auth,COURSE,LESSON,false);
        verify(outbox).recordReversal(COURSE,USER,LESSON,0,2,false);
    }
    @Test void managerReversalDoesNotPublishLearnerEvent(){
        var viewer=new CourseAccessService.ReaderAccess(new CourseDetails(COURSE,"Course",8,"PUBLISHED"),USER,true);
        when(access.requireReader(auth,COURSE)).thenReturn(viewer);
        when(completion.completed(COURSE,USER)).thenReturn(List.of(LESSON));
        when(completion.set(COURSE,LESSON,USER,false)).thenReturn(true);
        service.set(auth,COURSE,LESSON,false);
        verifyNoInteractions(outbox);
    }

}
