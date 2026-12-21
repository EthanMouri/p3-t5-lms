package com.rev.lms.content.controller;

import com.rev.lms.content.dto.response.CourseModulesResponse;
import com.rev.lms.content.dto.response.LessonEditorResponse;
import com.rev.lms.content.dto.response.ModuleEditorContext;
import com.rev.lms.content.dto.response.ModuleSummary;
import com.rev.lms.content.dto.response.PublishedLessonResponse;
import com.rev.lms.content.repository.ContentLocationRepository;
import com.rev.lms.content.service.ContentOrganizationService;
import com.rev.lms.content.service.ContentOrganizationService.CourseContext;
import com.rev.lms.content.service.CourseAccessService;
import com.rev.lms.content.service.ModuleContentService;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ContentControllersTest {
    private static final String BASE = "/api/v1/module3/courses/25";
    private static final int COURSE = 25;
    private static final String MODULE = UUID.randomUUID().toString();
    private static final String LESSON = UUID.randomUUID().toString();
    private static final String OTHER_MODULE = UUID.randomUUID().toString();
    private static final Map<String, Object> CONTENT = Map.of("name", "Example");
    private static final CourseContext CONTEXT = new CourseContext(COURSE, "DRAFT", 8);
    private final Authentication auth = new JwtAuthenticationToken(
            Jwt.withTokenValue("token").header("alg", "RS256").subject("8")
                    .claim("status", "ACTIVE").build(),
            List.of(new SimpleGrantedAuthority("ROLE_TEACHER")));

    private MockMvc mvc;
    private ModuleContentService content;
    private CourseAccessService access;
    private ContentOrganizationService organization;
    private ContentLocationRepository locations;

    @BeforeEach
    void setup() {
        content = mock(ModuleContentService.class);
        access = mock(CourseAccessService.class);
        organization = mock(ContentOrganizationService.class);
        locations = mock(ContentLocationRepository.class);
        when(access.requireManager(auth, COURSE)).thenReturn(CONTEXT);
        when(locations.courseForModule(MODULE)).thenReturn(Optional.of(COURSE));
        when(locations.courseForLesson(LESSON)).thenReturn(Optional.of(COURSE));
        mvc = MockMvcBuilders.standaloneSetup(new ModuleContentController(content, locations),
                        new CourseManagementController(access, organization, locations, org.mockito.Mockito.mock(com.rev.lms.content.client.AssessmentModuleDeletionClient.class)),
                        new LessonEditorController(access, organization, locations))
                .setControllerAdvice(new LearningContentExceptionHandler()).build();
    }

    @Test
    void legacyAndProject3CourseReadsExposeSameShape() throws Exception {
        when(content.loadModules(auth, COURSE, false)).thenReturn(new CourseModulesResponse(COURSE, "Course",
                List.of(new ModuleSummary(MODULE, "Module", 0, List.of())), true,
                List.of(LESSON), Map.of(), Instant.now()));
        for (String path : List.of(BASE + "/modules", "/api/v1/courses/25/content", "/api/v1/courses/25/modules")) {
            mvc.perform(get(path).principal(auth))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.courseId").value(COURSE))
                    .andExpect(jsonPath("$.courseTitle").value("Course"))
                    .andExpect(jsonPath("$.modules[0].id").value(MODULE))
                    .andExpect(jsonPath("$.canManage").value(true))
                    .andExpect(jsonPath("$.completedLessonIds[0]").value(LESSON))
                    .andExpect(jsonPath("$.assessments").isMap())
                    .andExpect(jsonPath("$.serverNow").exists());
        }
        verify(content, times(3)).loadModules(auth, COURSE, false);
    }

    @Test
    void editorOptionIsForwarded() throws Exception {
        when(content.loadModules(auth, COURSE, true)).thenReturn(new CourseModulesResponse(COURSE, "Course", List.of(),
                true, List.of(), Map.of(), Instant.now()));
        mvc.perform(get(BASE + "/modules").param("editing", "true").principal(auth))
                .andExpect(status().isOk());
        verify(content).loadModules(auth, COURSE, true);
    }

    @Test
    void publishedLessonUsesOriginalShapeAndUuidOnlyAlias() throws Exception {
        when(content.loadLesson(auth, COURSE, LESSON)).thenReturn(
                new PublishedLessonResponse(LESSON, MODULE, COURSE, CONTENT, true, true));
        for (String path : List.of(BASE + "/lessons/" + LESSON, "/api/v1/lessons/" + LESSON)) {
            mvc.perform(get(path).principal(auth))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.content.name").value("Example"))
                    .andExpect(jsonPath("$.completed").value(true)).andExpect(jsonPath("$.canManage").value(true))
                    .andExpect(jsonPath("$.draft").doesNotExist());
        }
    }

    @Test
    void createModulePreservesLegacyLocationAndCreatedStatus() throws Exception {
        when(organization.createModule(CONTEXT, "New module")).thenReturn(new ModuleSummary(MODULE, "New module", 0, List.of()));
        for (String path : List.of(BASE + "/modules", "/api/v1/courses/25/modules")) {
            mvc.perform(post(path).principal(auth).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"New module\"}"))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(MODULE));
        }
        verify(organization, times(2)).createModule(CONTEXT, "New module");
    }

    @Test
    void renameAndDeleteReturnNoContent() throws Exception {
        mvc.perform(put(BASE + "/modules/" + MODULE).principal(auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Renamed\"}")).andExpect(status().isNoContent());
        mvc.perform(delete(BASE + "/modules/" + MODULE).principal(auth)).andExpect(status().isNoContent());
        verify(organization).renameModule(CONTEXT, MODULE, "Renamed");
        verify(organization).deleteModule(CONTEXT, MODULE);
    }

    @Test
    void moduleAndItemOrderUseCompleteIdListAndVersionedAlias() throws Exception {
        String body = "{\"ids\":[\"" + MODULE + "\"]}";
        mvc.perform(put(BASE + "/modules/order").principal(auth).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNoContent());
        mvc.perform(patch("/api/v1/modules/" + MODULE + "/order").principal(auth)
                        .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        mvc.perform(put(BASE + "/modules/" + MODULE + "/items/order").principal(auth)
                        .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isNoContent());
        verify(organization, times(2)).reorderModules(CONTEXT, List.of(MODULE));
        verify(organization).reorderItems(CONTEXT, MODULE, List.of(MODULE));
    }

    @Test
    void editorAndModuleContextKeepExistingResponses() throws Exception {
        when(organization.loadEditor(CONTEXT, LESSON)).thenReturn(editor());
        when(organization.moduleContext(CONTEXT, MODULE)).thenReturn(new ModuleEditorContext(COURSE, MODULE, "Module"));
        mvc.perform(get(BASE + "/lessons/" + LESSON + "/editor").principal(auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.draft.name").value("Example"))
                .andExpect(jsonPath("$.version").value(3));
        mvc.perform(get(BASE + "/modules/" + MODULE + "/editor").principal(auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.moduleName").value("Module"));
    }

    @Test
    void createLessonWithOriginalAndModuleOnlyRoutes() throws Exception {
        when(organization.createLesson(CONTEXT, MODULE, CONTENT, false)).thenReturn(editor());
        for (String path : List.of(BASE + "/modules/" + MODULE + "/lessons", "/api/v1/modules/" + MODULE + "/lessons")) {
            mvc.perform(post(path).principal(auth).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"content\":{\"name\":\"Example\"},\"publish\":false}"))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(LESSON));
        }
        verify(organization, times(2)).createLesson(CONTEXT, MODULE, CONTENT, false);
    }

    @Test
    void saveForwardsPublicationChoiceAndOptimisticVersion() throws Exception {
        when(organization.saveLesson(CONTEXT, LESSON, CONTENT, true, 2)).thenReturn(editor());
        mvc.perform(put(BASE + "/lessons/" + LESSON).principal(auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":{\"name\":\"Example\"},\"publish\":true,\"version\":2}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(3));
        verify(organization).saveLesson(CONTEXT, LESSON, CONTENT, true, 2);
    }

    @Test
    void moveAndDeleteUseOriginalUris() throws Exception {
        mvc.perform(put(BASE + "/lessons/" + LESSON + "/location").principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sourceModuleId\":\"" + MODULE + "\",\"targetModuleId\":\"" + OTHER_MODULE
                                + "\",\"targetIndex\":0}"))
                .andExpect(status().isNoContent());
        mvc.perform(delete(BASE + "/lessons/" + LESSON).principal(auth)).andExpect(status().isNoContent());
        verify(organization).moveLesson(CONTEXT, LESSON, MODULE, OTHER_MODULE, 0);
        verify(organization).deleteLesson(CONTEXT, LESSON);
    }

    @Test
    void permissionDenialPreventsOrganizationWrite() throws Exception {
        when(access.requireManager(auth, COURSE)).thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Permission denied."));
        mvc.perform(post(BASE + "/modules").principal(auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Forbidden\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value("Permission denied."));
        verifyNoInteractions(organization);
    }

    @Test
    void versionConflictIncludesOriginalMessage() throws Exception {
        when(organization.saveLesson(CONTEXT, LESSON, CONTENT, false, 1))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Reload before saving."));
        mvc.perform(put(BASE + "/lessons/" + LESSON).principal(auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":{\"name\":\"Example\"},\"publish\":false,\"version\":1}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("Reload before saving."));
    }

    @Test
    void malformedJsonDoesNotReachOrganization() throws Exception {
        mvc.perform(post(BASE + "/modules").principal(auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{incomplete"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").exists());
        verifyNoInteractions(organization);
    }

    @Test
    void unknownModuleAliasReturnsNotFound() throws Exception {
        when(locations.courseForModule(MODULE)).thenReturn(Optional.empty());
        mvc.perform(post("/api/v1/modules/" + MODULE + "/lessons").principal(auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":{},\"publish\":false}"))
                .andExpect(status().isNotFound());
        verifyNoInteractions(organization);
    }

    private LessonEditorResponse editor() {
        return new LessonEditorResponse(LESSON, MODULE, COURSE, 3, CONTENT, null, "Module");
    }

    @Test
    void assessmentReferenceStatusAndDeletionReservationAreReturnedByManagers() {
        var guard=mock(com.rev.lms.content.client.AssessmentModuleDeletionClient.class);
        var controller=new CourseManagementController(access,organization,locations,guard);
        var ref=new com.rev.lms.content.repository.ModuleMongoRepository.ReferenceStatus(8,true,MODULE);
        when(organization.assessmentReference(CONTEXT,7)).thenReturn(ref);
        org.junit.jupiter.api.Assertions.assertEquals(ref,controller.assessmentReference(auth,COURSE,7));
        var conflict=new ResponseStatusException(HttpStatus.CONFLICT,"Module not empty");
        doThrow(conflict).when(organization).deleteModule(CONTEXT,MODULE);
        org.junit.jupiter.api.Assertions.assertSame(conflict,
                org.junit.jupiter.api.Assertions.assertThrows(ResponseStatusException.class,()->controller.deleteModule(auth,COURSE,MODULE)));
        verify(guard).reserve(COURSE,MODULE,"token");
        verify(guard).release(COURSE,MODULE,"token");
        doThrow(new IllegalStateException("Cleanup down")).when(guard).release(COURSE,MODULE,"token");
        var second=org.junit.jupiter.api.Assertions.assertThrows(ResponseStatusException.class,()->controller.deleteModule(auth,COURSE,MODULE));
        org.junit.jupiter.api.Assertions.assertEquals(1,second.getSuppressed().length);
    }
    @Test void genericErrorsNeverDiscloseDatabaseDetails(){
        var handler=new LearningContentExceptionHandler();
        org.junit.jupiter.api.Assertions.assertEquals("The request could not be completed.",handler.handle(new ResponseStatusException(HttpStatus.NOT_FOUND)).getBody().get("message"));
        org.junit.jupiter.api.Assertions.assertEquals(503,handler.databaseFailure(new com.mongodb.MongoException("private details")).getStatusCode().value());
    }

}
