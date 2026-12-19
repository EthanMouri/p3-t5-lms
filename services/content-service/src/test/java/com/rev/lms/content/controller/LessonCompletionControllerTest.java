package com.rev.lms.content.controller;

import com.rev.lms.content.dto.response.CourseProgressResponse;
import com.rev.lms.content.dto.response.LessonProgressResponse;
import com.rev.lms.content.repository.ContentLocationRepository;
import com.rev.lms.content.service.LessonCompletionService;
import java.util.List;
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

class LessonCompletionControllerTest {
    private static final int COURSE = 25;
    private static final String LESSON = UUID.randomUUID().toString();
    private static final String LEGACY = "/api/v1/module3/courses/25/lessons/" + LESSON + "/completion";
    private static final String PROGRESS = "/api/v1/lessons/" + LESSON + "/progress";
    private final Authentication auth = new JwtAuthenticationToken(
            Jwt.withTokenValue("token").header("alg", "RS256").subject("12").claim("status", "ACTIVE").build(),
            List.of(new SimpleGrantedAuthority("ROLE_STUDENT")));
    private LessonCompletionService service;
    private ContentLocationRepository locations;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        service = mock(LessonCompletionService.class);
        locations = mock(ContentLocationRepository.class);
        when(locations.courseForLesson(LESSON)).thenReturn(Optional.of(COURSE));
        mvc = MockMvcBuilders.standaloneSetup(new LessonCompletionController(service, locations))
                .setControllerAdvice(new LearningContentExceptionHandler()).build();
    }

    @Test
    void originalCompletionEndpointKeepsExactBooleanResponse() throws Exception {
        when(service.set(auth, COURSE, LESSON, true)).thenReturn(true);
        mvc.perform(put(LEGACY).principal(auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"completed\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.completed").value(true))
                .andExpect(jsonPath("$.courseCompleted").doesNotExist());
        verify(service).set(auth, COURSE, LESSON, true);
    }

    @Test
    void versionedProgressResolvesCourseFromLessonAndReturnsCounts() throws Exception {
        when(service.recordProgress(auth, COURSE, LESSON, true)).thenReturn(
                new LessonProgressResponse(LESSON, COURSE, true, "COMPLETED", 2, 2, true));
        mvc.perform(put(PROGRESS).principal(auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"completed\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.lessonId").value(LESSON))
                .andExpect(jsonPath("$.courseId").value(COURSE))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.courseCompleted").value(true))
                .andExpect(jsonPath("$.totalLessons").value(2));
        verify(service).recordProgress(auth, COURSE, LESSON, true);
    }

    @Test
    void courseProgressReturnsOnlyOwnCompletionIds() throws Exception {
        when(service.courseProgress(auth, COURSE)).thenReturn(new CourseProgressResponse(COURSE, 1, 2, false, List.of(LESSON)));
        mvc.perform(get("/api/v1/courses/25/content/progress").principal(auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.completedLessons").value(1))
                .andExpect(jsonPath("$.totalLessons").value(2))
                .andExpect(jsonPath("$.completedLessonIds[0]").value(LESSON))
                .andExpect(jsonPath("$.courseCompleted").value(false));
    }

    @Test
    void permissionDenialKeepsStatusAndReadableError() throws Exception {
        when(service.recordProgress(auth, COURSE, LESSON, true))
                .thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not enrolled."));
        mvc.perform(put(PROGRESS).principal(auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"completed\":true}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value("You are not enrolled."));
    }

    @Test
    void unknownLessonReturnsNotFoundBeforeProgressCall() throws Exception {
        when(locations.courseForLesson(LESSON)).thenReturn(Optional.empty());
        mvc.perform(put(PROGRESS).principal(auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"completed\":true}"))
                .andExpect(status().isNotFound());
        verifyNoInteractions(service);
    }

    @Test
    void malformedRequestNeverReachesProgressService() throws Exception {
        mvc.perform(put(LEGACY).principal(auth).contentType(MediaType.APPLICATION_JSON).content("{invalid"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
