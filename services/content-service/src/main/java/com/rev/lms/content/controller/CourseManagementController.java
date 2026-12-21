package com.rev.lms.content.controller;

import com.rev.lms.content.dto.request.ContentOrderRequest;
import com.rev.lms.content.dto.request.ModuleNameRequest;
import com.rev.lms.content.dto.request.MoveLessonRequest;
import com.rev.lms.content.dto.response.ModuleSummary;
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
public class CourseManagementController {
    private final CourseAccessService access;
    private final ContentOrganizationService organization;
    private final ContentLocationRepository locations;
    private final com.rev.lms.content.client.AssessmentModuleDeletionClient deletion;

    public CourseManagementController(CourseAccessService access, ContentOrganizationService organization,
                                       ContentLocationRepository locations, com.rev.lms.content.client.AssessmentModuleDeletionClient deletion) {
        this.access = access;
        this.organization = organization;
        this.locations = locations;
        this.deletion=deletion;
    }

    @GetMapping("/api/v1/courses/{courseId}/modules/assessment-reference/{id}")
    public com.rev.lms.content.repository.ModuleMongoRepository.ReferenceStatus assessmentReference(Authentication authentication,@PathVariable int courseId,@PathVariable int id) {
        return organization.assessmentReference(access.requireManager(authentication,courseId),id);
    }

    @PostMapping(path = {"/api/v1/module3/courses/{courseId}/modules", "/api/v1/courses/{courseId}/modules"},
            consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ModuleSummary create(Authentication authentication, @PathVariable("courseId") int courseId,
                                @RequestBody ModuleNameRequest body) {
        return organization.createModule(access.requireManager(authentication, courseId), body.name());
    }

    @PutMapping(path = {"/api/v1/module3/courses/{courseId}/modules/{moduleId}",
            "/api/v1/courses/{courseId}/modules/{moduleId}"}, consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rename(Authentication authentication, @PathVariable("courseId") int courseId,
                       @PathVariable("moduleId") String moduleId, @RequestBody ModuleNameRequest body) {
        organization.renameModule(access.requireManager(authentication, courseId), moduleId, body.name());
    }

    @DeleteMapping({"/api/v1/module3/courses/{courseId}/modules/{moduleId}",
            "/api/v1/courses/{courseId}/modules/{moduleId}"})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteModule(Authentication authentication, @PathVariable("courseId") int courseId,
                             @PathVariable("moduleId") String moduleId) {
        var context=access.requireManager(authentication,courseId);
        organization.moduleContext(context,moduleId);
        String token=((org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken)authentication).getToken().getTokenValue();
        deletion.reserve(courseId,moduleId,token);
        try {
            organization.deleteModule(context,moduleId);
        } catch (ResponseStatusException failure) {
            // On a known domain refusal the module still exists and can remain editable.
            // Unknown database/transport outcomes keep the reservation for a safe idempotent retry.
            try { organization.moduleContext(context,moduleId); deletion.release(courseId,moduleId,token); }
            catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    @PutMapping(path = {"/api/v1/module3/courses/{courseId}/modules/order",
            "/api/v1/courses/{courseId}/modules/order"}, consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void moduleOrder(Authentication authentication, @PathVariable("courseId") int courseId,
                            @RequestBody ContentOrderRequest body) {
        organization.reorderModules(access.requireManager(authentication, courseId), body.ids());
    }

    // The versioned Project 3 path resolves the module's course and uses the same complete-order request.
    @PatchMapping(path = "/api/v1/modules/{moduleId}/order", consumes = MediaType.APPLICATION_JSON_VALUE)
    public void moduleOrderById(Authentication authentication, @PathVariable("moduleId") String moduleId,
                                @RequestBody ContentOrderRequest body) {
        ModuleContentService.requireUuid(moduleId);
        int courseId = locations.courseForModule(moduleId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Module not found."));
        organization.reorderModules(access.requireManager(authentication, courseId), body.ids());
    }

    @PutMapping(path = {"/api/v1/module3/courses/{courseId}/modules/{moduleId}/items/order",
            "/api/v1/courses/{courseId}/modules/{moduleId}/items/order"}, consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void itemOrder(Authentication authentication, @PathVariable("courseId") int courseId,
                          @PathVariable("moduleId") String moduleId, @RequestBody ContentOrderRequest body) {
        organization.reorderItems(access.requireManager(authentication, courseId), moduleId, body.ids());
    }

    @PutMapping(path = "/api/v1/module3/courses/{courseId}/lessons/{lessonId}/location",
            consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void move(Authentication authentication, @PathVariable("courseId") int courseId,
                     @PathVariable("lessonId") String lessonId, @RequestBody MoveLessonRequest body) {
        organization.moveLesson(access.requireManager(authentication, courseId),
                lessonId, body.sourceModuleId(), body.targetModuleId(), body.targetIndex());
    }

    @DeleteMapping("/api/v1/module3/courses/{courseId}/lessons/{lessonId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLesson(Authentication authentication, @PathVariable("courseId") int courseId,
                             @PathVariable("lessonId") String lessonId) {
        organization.deleteLesson(access.requireManager(authentication, courseId), lessonId);
    }
}
