package com.rev.lms.content.service;

import com.rev.lms.content.client.AssessmentServiceClient;
import com.rev.lms.content.client.CourseServiceClient.CourseDetails;
import com.rev.lms.content.dto.response.AssessmentSummary;
import com.rev.lms.content.dto.response.LessonListingSummary;
import com.rev.lms.content.dto.response.ModuleItemSummary;
import com.rev.lms.content.dto.response.ModuleSummary;
import com.rev.lms.content.repository.LessonCompletionRepository;
import com.rev.lms.content.repository.LessonMongoRepository;
import com.rev.lms.content.repository.ModuleMongoRepository;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ContentReadingEdgeCasesTest {
    private final CourseAccessService access=mock(CourseAccessService.class);
    private final ModuleMongoRepository modules=mock(ModuleMongoRepository.class);
    private final LessonMongoRepository lessons=mock(LessonMongoRepository.class);
    private final LessonCompletionRepository completion=mock(LessonCompletionRepository.class);
    private final AssessmentServiceClient assessments=mock(AssessmentServiceClient.class);
    private final Authentication auth=new JwtAuthenticationToken(Jwt.withTokenValue("token").header("alg","RS256").subject("12").build());
    private final ModuleContentService service=new ModuleContentService(access,modules,lessons,completion,assessments);
    private static final int COURSE=25, USER=12;
    private static final String MODULE=UUID.randomUUID().toString(), LESSON=UUID.randomUUID().toString();

    @BeforeEach void setup() {
        when(access.requireReader(auth,COURSE)).thenReturn(new CourseAccessService.ReaderAccess(
                new CourseDetails(COURSE,"Course",8,"PUBLISHED"),USER,true));
        when(modules.findModules(COURSE)).thenReturn(List.of(new ModuleSummary(MODULE,"Module",0,List.of())));
        when(lessons.findPublishedTitles(eq(COURSE),anyList())).thenReturn(Map.of());
        when(lessons.findEditorSummaries(eq(COURSE),anyList())).thenReturn(Map.of());
        when(lessons.findCreationDates(eq(COURSE),anyList())).thenReturn(Map.of());
        when(completion.completed(COURSE,USER)).thenReturn(List.of());
    }

    private ModuleItemSummary item(String row,String module,String kind,String lesson,Integer assessment) {
        return new ModuleItemSummary(row,module,kind,lesson,assessment,0,"","",null);
    }
    private AssessmentSummary assessment(int id,int course,String title,boolean archived) {
        return new AssessmentSummary(id,course,MODULE,title,"Example",null,null,20,2,5,1,null,null,false,archived,1,"Published");
    }

    @Test void skipsItemsWithNoModuleOrReferenceOrUsableTitle() {
        when(modules.findItems(COURSE)).thenReturn(List.of(
                item("orphan","missing-module","LESSON",LESSON,null),
                item("empty-lesson",MODULE,"LESSON",null,null),
                item("empty-assessment",MODULE,"ASSESSMENT",null,null),
                item("unsupported",MODULE,"OTHER",null,null),
                item("valid",MODULE,"LESSON",LESSON,null)));
        when(assessments.forCourse(COURSE,false,"token")).thenReturn(Map.of());
        when(assessments.forCourse(COURSE,true,"token")).thenReturn(Map.of());
        when(lessons.findPublishedTitles(eq(COURSE),anyList())).thenReturn(Map.of(LESSON," "));
        assertTrue(service.loadModules(auth,COURSE,false).modules().getFirst().items().isEmpty());
        assertTrue(service.loadModules(auth,COURSE,true).modules().getFirst().items().isEmpty());
    }

    @Test void hidesAssessmentWithMissingWrongCourseArchivedOrBlankSummary() {
        when(modules.findItems(COURSE)).thenReturn(List.of(
                item("missing",MODULE,"ASSESSMENT",null,10),
                item("wrong-course",MODULE,"ASSESSMENT",null,11),
                item("archived",MODULE,"ASSESSMENT",null,12),
                item("missing-title",MODULE,"ASSESSMENT",null,13),
                item("blank-title",MODULE,"ASSESSMENT",null,14),
                item("visible",MODULE,"ASSESSMENT",null,15)));
        when(assessments.forCourse(COURSE,false,"token")).thenReturn(Map.of(
                11,assessment(11,26,"Other",false),
                12,assessment(12,25,"Archived",true),
                13,assessment(13,25,null,false),
                14,assessment(14,25," ",false),
                15,assessment(15,25,"Visible",false)));
        var result=service.loadModules(auth,COURSE,false);
        assertEquals(Set.of(15),result.assessments().keySet());
        assertEquals(List.of("visible"),result.modules().getFirst().items().stream().map(ModuleItemSummary::id).toList());
    }

    @Test void rejectsNullAndNoncanonicalLessonIds() {
        for(String id:new String[]{null,"1-1-1-1-1"}) {
            assertEquals(HttpStatus.BAD_REQUEST,
                    assertThrows(ResponseStatusException.class,()->ModuleContentService.requireUuid(id)).getStatusCode());
        }
    }
}
