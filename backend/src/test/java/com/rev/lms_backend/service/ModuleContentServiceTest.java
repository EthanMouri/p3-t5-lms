/** Checks SQL membership, published-only reads, ordering, and authorization boundaries. */
package com.rev.lms_backend.service;
import com.rev.lms_backend.repository.LessonMongoRepository;
import com.rev.lms_backend.repository.ModuleSqlRepository;
import com.rev.lms_backend.model.ClassModel;
import com.rev.lms_backend.dto.response.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.security.Principal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ModuleContentServiceTest {
    static final String LESSON = "d0ee025f-a0ab-484b-aa25-cbc28e6249c2";
    static final String OTHER = "b4a71b11-4b9f-4231-a5e5-eda5e38e2ccc";
    static final String MODULE = "dc20fddb-b01e-444a-9f83-5e98558463c5";
    static final String SECOND_MODULE = "ef448b85-6107-43f0-b779-6f429f089532";
    CourseAccessService access; ModuleSqlRepository modules; LessonMongoRepository lessons; ModuleContentService service;
    Principal reader = () -> "student@example.com";
    @BeforeEach void setup() {
        access = mock(CourseAccessService.class); modules = mock(ModuleSqlRepository.class); lessons = mock(LessonMongoRepository.class);
        service = new ModuleContentService(access, modules, lessons);
        ClassModel course = new ClassModel(); course.setClassName("Java Foundations");
        when(access.requireReader(reader, 2)).thenReturn(course);
    }
    @Test void denialPreventsAllContentQueries() {
        when(access.requireReader(reader, 2)).thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN));
        assertThrows(ResponseStatusException.class, () -> service.loadModules(reader, 2));
        assertThrows(ResponseStatusException.class, () -> service.loadLesson(reader, 2, LESSON));
        verifyNoInteractions(modules, lessons);
    }
    @Test void preservesSqlOrderAndOmitsUnpublishedLessons() {
        when(modules.findModules(2)).thenReturn(List.of(new ModuleSummary(MODULE,"Basics",0,List.of()),new ModuleSummary(SECOND_MODULE,"Next",1,List.of())));
        when(modules.findItems(2)).thenReturn(List.of(
            new ModuleItemSummary("19d642c5-2185-4dc2-9f61-6b7f9f4f7e2a",MODULE,"lesson",LESSON,null,0,null),
            new ModuleItemSummary("93c9087d-a4b1-4fde-bd03-557461b15b85",MODULE,"lesson",OTHER,null,1,null),
            new ModuleItemSummary("7f8c9d0e-6512-4b30-90e7-81f6ae91814c",MODULE,"assessment",null,7,2,"Quiz")));
        when(lessons.findPublishedTitles(2,List.of(LESSON,OTHER))).thenReturn(Map.of(LESSON,"Hello Java"));
        CourseModulesResponse result = service.loadModules(reader,2);
        assertEquals("Java Foundations",result.courseTitle()); assertEquals(2,result.modules().size());
        assertEquals(List.of("19d642c5-2185-4dc2-9f61-6b7f9f4f7e2a","7f8c9d0e-6512-4b30-90e7-81f6ae91814c"),result.modules().getFirst().items().stream().map(ModuleItemSummary::id).toList());
        assertEquals("Hello Java",result.modules().getFirst().items().getFirst().title());
        assertTrue(result.modules().get(1).items().isEmpty());
    }
    @Test void listsAllFortyPublishedLessonReferences() {
        List<ModuleSummary> headers = new ArrayList<>(); List<ModuleItemSummary> items = new ArrayList<>(); Map<String,String> titles = new HashMap<>();
        int[] sizes = {3,4,5,3,4,5,3,4,5,4};
        for (int m=0;m<sizes.length;m++) {
            String moduleId = UUID.randomUUID().toString(); headers.add(new ModuleSummary(moduleId,"Module " + m,m,List.of()));
            for(int p=0;p<sizes[m];p++) {
                String id=UUID.randomUUID().toString(); titles.put(id,"Lesson");
                items.add(new ModuleItemSummary(UUID.randomUUID().toString(),moduleId,"lesson",id,null,p,null));
            }
        }
        when(modules.findModules(2)).thenReturn(headers); when(modules.findItems(2)).thenReturn(items);
        when(lessons.findPublishedTitles(eq(2),anyList())).thenReturn(titles);
        CourseModulesResponse result=service.loadModules(reader,2);
        assertEquals(10,result.modules().size()); assertEquals(40,result.modules().stream().mapToInt(m->m.items().size()).sum());
        for(int m=0;m<sizes.length;m++) assertEquals(sizes[m],result.modules().get(m).items().size());
    }
    @Test void unknownSqlMembershipPreventsMongoRead() {
        when(modules.findLessonModule(2,LESSON)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,()->service.loadLesson(reader,2,LESSON)).getStatusCode());
        verifyNoInteractions(lessons);
    }
    @Test void missingPublishedSnapshotReturnsNotFound() {
        when(modules.findLessonModule(2,LESSON)).thenReturn(Optional.of(MODULE)); when(lessons.findPublished(2,LESSON)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,()->service.loadLesson(reader,2,LESSON)).getStatusCode());
    }
    @Test void returnsPublishedContentAndSqlModuleLocation() {
        Map<String,Object> content=Map.of("name","Hello Java","description",Map.of("type","doc"));
        when(modules.findLessonModule(2,LESSON)).thenReturn(Optional.of(SECOND_MODULE));
        when(lessons.findPublished(2,LESSON)).thenReturn(Optional.of(content));
        PublishedLessonResponse result=service.loadLesson(reader,2,LESSON);
        assertEquals(LESSON,result.id()); assertEquals(SECOND_MODULE,result.moduleId()); assertSame(content,result.content());
    }
    @Test void rejectsNameBasedLessonId() {
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,()->service.loadLesson(reader,2,"java-variables")).getStatusCode());
        verifyNoInteractions(modules,lessons);
    }
    @Test void rejectsAbbreviatedUuid() {
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,()->service.loadLesson(reader,2,"1-1-1-1-1")).getStatusCode());
        verifyNoInteractions(modules,lessons);
    }
    @Test void rejectsNullLessonIdBeforeCheckingMembership() {
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,
            ()->service.loadLesson(reader,2,null)).getStatusCode());
        verifyNoInteractions(modules,lessons);
    }
    @Test void editorModeChecksManagementBeforeReadingDrafts() {
        when(access.requireManager(reader,2)).thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN));
        assertThrows(ResponseStatusException.class,()->service.loadModules(reader,2,true));verifyNoInteractions(modules,lessons);
    }
    @Test void editorModeUsesDraftTitlesAndReportsPermission() {
        when(modules.findModules(2)).thenReturn(List.of(new ModuleSummary(MODULE,"Basics",0,List.of())));
        when(modules.findItems(2)).thenReturn(List.of(new ModuleItemSummary("19d642c5-2185-4dc2-9f61-6b7f9f4f7e2a",MODULE,"lesson",LESSON,null,0,null)));
        when(lessons.findEditorSummaries(2,List.of(LESSON))).thenReturn(Map.of(LESSON,new LessonListingSummary("Changed draft title","Draft changes")));
        when(access.canManage(reader,2)).thenReturn(true);
        var result=service.loadModules(reader,2,true);assertTrue(result.canManage());
        assertEquals("Changed draft title",result.modules().getFirst().items().getFirst().title());
        assertEquals("Draft changes",result.modules().getFirst().items().getFirst().status());
        verify(access).requireManager(reader,2);verify(lessons,never()).findPublishedTitles(anyInt(),anyList());
    }
    @Test void editorOmitsMissingDraftsBlankTitlesAndItemsWithoutAHeader() {
        when(modules.findModules(2)).thenReturn(List.of(new ModuleSummary(MODULE,"Basics",0,List.of())));
        when(modules.findItems(2)).thenReturn(List.of(
            new ModuleItemSummary("lesson-row",MODULE,"lesson",LESSON,null,0,null),
            new ModuleItemSummary("blank-row",MODULE,"assessment",null,8,1," "),
            new ModuleItemSummary("orphan-row",SECOND_MODULE,"assessment",null,9,0,"Orphan")));
        when(lessons.findEditorSummaries(2,List.of(LESSON))).thenReturn(Map.of());

        var result=service.loadModules(reader,2,true);

        assertTrue(result.modules().getFirst().items().isEmpty());
        assertFalse(result.canManage());
    }

}
