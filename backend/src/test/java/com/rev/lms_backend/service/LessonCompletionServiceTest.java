/** Private lesson completion never accepts a target student's identity from the browser. */
package com.rev.lms_backend.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.*;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.*;

class LessonCompletionServiceTest {
    @Test
    void savesOnlyTheCurrentAccountsCompletion() {
        var access = mock(CourseAccessService.class);
        var modules = mock(ModuleSqlRepository.class);
        var lessons = mock(LessonMongoRepository.class);
        var completion = mock(LessonCompletionRepository.class);
        var service = new LessonCompletionService(access, modules, lessons, completion);
        Principal p = () -> "teacher@example.com";
        Users user = new Users();
        user.setUserId(11);
        when(access.requireCurrent(p)).thenReturn(user);
        when(modules.findLessonModule(2, "lesson")).thenReturn(Optional.of("module"));
        when(lessons.findPublished(2, "lesson"))
                .thenReturn(Optional.of(Map.of("name", "Variables")));
        assertTrue(service.set(p, 2, "lesson", true));
        assertFalse(service.set(p, 2, "lesson", false));
        verify(completion).set(2, "lesson", 11, true);
        verify(completion).set(2, "lesson", 11, false);
        verify(access, times(2)).requireReader(p, 2);
    }

    @Test
    void listReadsOnlyTheCurrentUsersCompletions() {
        var access = mock(CourseAccessService.class);
        var modules = mock(ModuleSqlRepository.class);
        var lessons = mock(LessonMongoRepository.class);
        var completion = mock(LessonCompletionRepository.class);
        var service = new LessonCompletionService(access, modules, lessons, completion);
        Principal principal = () -> "student@example.com";
        Users user = new Users();
        user.setUserId(17);
        when(access.requireCurrent(principal)).thenReturn(user);
        when(completion.completed(4, 17)).thenReturn(List.of("lesson-a"));

        assertEquals(List.of("lesson-a"), service.list(principal, 4));
        verify(access).requireReader(principal, 4);
        verify(completion).completed(4, 17);
    }

    @Test
    void rejectsMissingValueOrUnregisteredAndUnpublishedLessons() {
        var access = mock(CourseAccessService.class);
        var modules = mock(ModuleSqlRepository.class);
        var lessons = mock(LessonMongoRepository.class);
        var completion = mock(LessonCompletionRepository.class);
        var service = new LessonCompletionService(access, modules, lessons, completion);
        Principal principal = () -> "student@example.com";
        Users user = new Users();
        user.setUserId(17);
        when(access.requireCurrent(principal)).thenReturn(user);

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.set(principal, 4, "lesson-a", null)).getStatusCode());

        when(modules.findLessonModule(4, "lesson-a")).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.set(principal, 4, "lesson-a", true)).getStatusCode());

        when(modules.findLessonModule(4, "lesson-a")).thenReturn(Optional.of("module-a"));
        when(lessons.findPublished(4, "lesson-a")).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.set(principal, 4, "lesson-a", true)).getStatusCode());
        verifyNoInteractions(completion);
    }
}
