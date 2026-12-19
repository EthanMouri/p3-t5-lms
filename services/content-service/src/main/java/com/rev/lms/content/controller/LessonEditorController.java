package com.rev.lms.content.controller;

import com.rev.lms.content.dto.request.CreateLessonRequest;
import com.rev.lms.content.dto.request.SaveLessonRequest;
import com.rev.lms.content.dto.response.LessonEditorResponse;
import com.rev.lms.content.dto.response.ModuleEditorContext;
import com.rev.lms.content.repository.ContentLocationRepository;
import com.rev.lms.content.service.ContentOrganizationService;
import com.rev.lms.content.service.CourseAccessService;
import com.rev.lms.content.service.ModuleContentService;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@PreAuthorize("hasAnyRole('ADMIN','TEACHER','TRAINER')")
public class LessonEditorController {
    private final CourseAccessService access;
    private final ContentOrganizationService organization;
    private final ContentLocationRepository locations;

    public LessonEditorController(CourseAccessService access, ContentOrganizationService organization,
                                  ContentLocationRepository locations) {
        this.access = access;
        this.organization = organization;
        this.locations = locations;
    }

    @GetMapping("/api/v1/module3/courses/{courseId}/lessons/{lessonId}/editor")
    public LessonEditorResponse editor(Authentication authentication, @PathVariable("courseId") int courseId,
                                       @PathVariable("lessonId") String lessonId) {
        return organization.loadEditor(access.requireManager(authentication, courseId), lessonId);
    }

    @GetMapping({"/api/v1/module3/courses/{courseId}/modules/{moduleId}/editor",
            "/api/v1/courses/{courseId}/modules/{moduleId}/editor"})
    public ModuleEditorContext moduleContext(Authentication authentication, @PathVariable("courseId") int courseId,
                                             @PathVariable("moduleId") String moduleId) {
        return organization.moduleContext(access.requireManager(authentication, courseId), moduleId);
    }

    @PostMapping(path = {"/api/v1/module3/courses/{courseId}/modules/{moduleId}/lessons",
            "/api/v1/courses/{courseId}/modules/{moduleId}/lessons"}, consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public LessonEditorResponse create(Authentication authentication, @PathVariable("courseId") int courseId,
                                        @PathVariable("moduleId") String moduleId, @RequestBody CreateLessonRequest body) {
        return organization.createLesson(access.requireManager(authentication, courseId),
                moduleId, body.content(), body.publish());
    }

    @PostMapping(path = "/api/v1/modules/{moduleId}/lessons", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public LessonEditorResponse createByModule(Authentication authentication, @PathVariable("moduleId") String moduleId,
                                                @RequestBody CreateLessonRequest body) {
        ModuleContentService.requireUuid(moduleId);
        int courseId = locations.courseForModule(moduleId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Module not found."));
        return create(authentication, courseId, moduleId, body);
    }

    @PutMapping(path = "/api/v1/module3/courses/{courseId}/lessons/{lessonId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public LessonEditorResponse save(Authentication authentication, @PathVariable("courseId") int courseId,
                                      @PathVariable("lessonId") String lessonId, @RequestBody SaveLessonRequest body) {
        return organization.saveLesson(access.requireManager(authentication, courseId),
                lessonId, body.content(), body.publish(), body.version());
    }
}
