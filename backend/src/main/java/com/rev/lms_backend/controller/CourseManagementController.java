/** Exposes teacher/admin module organization and lesson removal operations. */
package com.rev.lms_backend.controller;
import com.rev.lms_backend.dto.request.*;
import com.rev.lms_backend.dto.response.ModuleSummary;
import com.rev.lms_backend.service.CourseManagementService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;

/** Every operation delegates to a real ownership/admin permission check. */
@RestController
@RequestMapping("/api/v1/module3/courses/{courseId}")
public class CourseManagementController {
    private final CourseManagementService service;
    /** Receives the course management service from Spring. */
    public CourseManagementController(CourseManagementService service) { this.service = service; }
    /** Creates an empty UUID-based module. */
    @PostMapping(path = "/modules", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ModuleSummary create(Principal principal, @PathVariable("courseId") int courseId, @RequestBody ModuleNameRequest body) {
        return service.createModule(principal, courseId, body.name());
    }
    /** Renames display text while preserving identity and order. */
    @PutMapping(path = "/modules/{moduleId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rename(Principal principal, @PathVariable("courseId") int courseId, @PathVariable("moduleId") String moduleId, @RequestBody ModuleNameRequest body) {
        service.renameModule(principal, courseId, moduleId, body.name());
    }
    /** Deletes only an empty module, without cascading into course content. */
    @DeleteMapping("/modules/{moduleId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteModule(Principal principal, @PathVariable("courseId") int courseId, @PathVariable("moduleId") String moduleId) {
        service.deleteModule(principal, courseId, moduleId);
    }
    /** Saves a complete module permutation. */
    @PutMapping(path = "/modules/order", consumes = MediaType.APPLICATION_JSON_VALUE) @ResponseStatus(HttpStatus.NO_CONTENT)
    public void moduleOrder(Principal principal, @PathVariable("courseId") int courseId, @RequestBody ContentOrderRequest body) {
        service.reorderModules(principal, courseId, body.ids());
    }
    /** Saves a complete mixed-content order inside one module. */
    @PutMapping(path = "/modules/{moduleId}/items/order", consumes = MediaType.APPLICATION_JSON_VALUE) @ResponseStatus(HttpStatus.NO_CONTENT)
    public void itemOrder(Principal principal, @PathVariable("courseId") int courseId, @PathVariable("moduleId") String moduleId, @RequestBody ContentOrderRequest body) {
        service.reorderItems(principal, courseId, moduleId, body.ids());
    }
    /** Moves a lesson within/between modules, retaining lesson identity and publication state. */
    @PutMapping(path = "/lessons/{lessonId}/location", consumes = MediaType.APPLICATION_JSON_VALUE) @ResponseStatus(HttpStatus.NO_CONTENT)
    public void move(Principal principal, @PathVariable("courseId") int courseId, @PathVariable("lessonId") String lessonId, @RequestBody MoveLessonRequest body) {
        service.moveLesson(principal, courseId, lessonId, body.sourceModuleId(), body.targetModuleId(), body.targetIndex());
    }
    /** Removes a lesson from the course and archives its stored document for recovery. */
    @DeleteMapping("/lessons/{lessonId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLesson(Principal principal, @PathVariable("courseId") int courseId, @PathVariable("lessonId") String lessonId) {
        service.deleteLesson(principal, courseId, lessonId);
    }
}
