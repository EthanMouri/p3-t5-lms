/** Exposes permission-checked lesson editing, creation, and publishing endpoints. */
package com.rev.lms_backend.controller;
import com.rev.lms_backend.dto.request.CreateLessonRequest;
import com.rev.lms_backend.dto.request.SaveLessonRequest;
import com.rev.lms_backend.dto.response.LessonEditorResponse;
import com.rev.lms_backend.dto.response.ModuleEditorContext;
import com.rev.lms_backend.service.LessonEditorService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;

/** Requires the existing signed-in cookie and server-side course ownership checks. */
@RestController
@RequestMapping("/api/v1/module3/courses/{courseId}")
public class LessonEditorController {
    private final LessonEditorService service;
    /** Receives the lesson editor service from Spring. */
    public LessonEditorController(LessonEditorService service) { this.service = service; }
    /** Loads an authorized editable draft and its concurrency version. */
    @GetMapping("/lessons/{lessonId}/editor")
    public LessonEditorResponse editor(Principal principal, @PathVariable("courseId") int courseId,
                                        @PathVariable("lessonId") String lessonId) {
        return service.load(principal, courseId, lessonId);
    }
    /** Gets permission-checked new-lesson context without loading a full course list. */
    @GetMapping("/modules/{moduleId}/editor")
    public ModuleEditorContext moduleContext(Principal principal, @PathVariable("courseId") int courseId,
                                              @PathVariable("moduleId") String moduleId) {
        return service.moduleContext(principal, courseId, moduleId);
    }
    /** Creates a lesson with a server-generated UUID and creation audit values. */
    @PostMapping(path = "/modules/{moduleId}/lessons", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public LessonEditorResponse create(Principal principal, @PathVariable("courseId") int courseId,
                                        @PathVariable("moduleId") String moduleId, @RequestBody CreateLessonRequest request) {
        return service.create(principal, courseId, moduleId, request.content(), request.publish());
    }
    /** Saves or publishes using the loaded version; browser audit fields are not used. */
    @PutMapping(path = "/lessons/{lessonId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public LessonEditorResponse save(Principal principal, @PathVariable("courseId") int courseId,
                                      @PathVariable("lessonId") String lessonId, @RequestBody SaveLessonRequest request) {
        return service.save(principal, courseId, lessonId, request.content(), request.publish(), request.version());
    }
}
