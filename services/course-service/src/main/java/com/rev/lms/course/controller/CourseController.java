package com.rev.lms.course.controller;

import com.rev.lms.course.client.IdentityProfileClient;
import com.rev.lms.course.dto.CoursePage;
import com.rev.lms.course.dto.CourseRequest;
import com.rev.lms.course.dto.CourseResponse;
import com.rev.lms.course.model.Course;
import com.rev.lms.course.security.CourseActor;
import com.rev.lms.course.service.CourseService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
public class CourseController {
    private static final String MANAGER = "hasAnyRole('ADMIN','TEACHER','TRAINER')";
    private final CourseService service;
    private final IdentityProfileClient identity;
    private final com.rev.lms.course.client.ContentLessonCountClient content;
    public CourseController(CourseService service, IdentityProfileClient identity, com.rev.lms.course.client.ContentLessonCountClient content) {
        this.service = service;
        this.identity = identity;
        this.content = content;
    }

    @GetMapping("/api/courses")
    public List<CourseResponse> legacyCatalog(Authentication authentication) {
        return content.withCounts(service.published(), authentication).stream().map(course -> CourseResponse.from(course, null)).toList();
    }

    /** Archived metadata remains readable; this never grants access to course content. */
    @GetMapping("/api/v1/courses/history-catalog")
    public List<CourseResponse> historyCatalog(Authentication authentication) {
        CourseActor.from(authentication);
        return content.withCounts(service.publishedOrArchived(), authentication).stream().map(course -> CourseResponse.from(course,null)).toList();
    }

    @GetMapping("/api/classes/management")
    @PreAuthorize(MANAGER)
    public List<CourseResponse> management(Authentication authentication) {
        return content.withCounts(service.manageable(CourseActor.from(authentication)),authentication)
                .stream().map(course -> CourseResponse.from(course,null)).toList();
    }

    @GetMapping("/api/classes/teaching")
    @PreAuthorize(MANAGER)
    public List<CourseResponse> teaching(Authentication authentication) {
        CourseActor actor = CourseActor.from(authentication);
        String name = identity.ownName(actor).orElse(null);
        return content.withCounts(service.owned(actor), authentication).stream().map(course -> CourseResponse.from(course, name)).toList();
    }

    @PostMapping("/api/classes")
    @PreAuthorize(MANAGER)
    @ResponseStatus(HttpStatus.CREATED)
    public CourseResponse legacyCreate(Authentication authentication, @Valid @RequestBody CourseRequest request) {
        CourseActor actor = CourseActor.from(authentication);
        String name = identity.ownName(actor).orElse(null);
        Course course = service.create(actor, request, true, name);
        return CourseResponse.from(course, name);
    }

    @GetMapping("/api/v1/courses")
    public CoursePage search(Authentication authentication,
                             @RequestParam(defaultValue = "") String q,
                             @RequestParam(defaultValue = "") String category,
                             @RequestParam(defaultValue = "") String level,
                             @RequestParam(defaultValue = "title,asc") String sort,
                             @RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "20") int size) {
        CourseActor.from(authentication);
        var result = service.search(q, category, level, sort, page, size);
        return new CoursePage(content.withCounts(result.content(),authentication),result.number(),result.size(),result.totalElements(),result.totalPages());
    }

    @GetMapping("/api/v1/courses/categories")
    public List<String> categories(Authentication authentication) {
        CourseActor.from(authentication);
        return service.categories();
    }

    @GetMapping("/api/v1/courses/mine")
    @PreAuthorize(MANAGER)
    public List<Course> mine(Authentication authentication) {
        return service.manageable(CourseActor.from(authentication));
    }

    @GetMapping({"/api/v1/courses/{courseId}", "/api/courses/{courseId}"})
    public Course details(Authentication authentication, @PathVariable int courseId) {
        return service.get(courseId, CourseActor.from(authentication));
    }

    @PostMapping("/api/v1/courses")
    @PreAuthorize(MANAGER)
    @ResponseStatus(HttpStatus.CREATED)
    public Course create(Authentication authentication, @Valid @RequestBody CourseRequest request) {
        CourseActor actor = CourseActor.from(authentication);
        return service.create(actor, request, false, identity.ownName(actor).orElse(null));
    }

    @PutMapping("/api/v1/courses/{courseId}")
    @PreAuthorize(MANAGER)
    public Course update(Authentication authentication, @PathVariable int courseId, @Valid @RequestBody CourseRequest request) {
        return service.update(courseId, CourseActor.from(authentication), request);
    }

    @PatchMapping("/api/v1/courses/{courseId}/publish")
    @PreAuthorize(MANAGER)
    public Course publish(Authentication authentication, @PathVariable int courseId) {
        return service.publish(courseId, CourseActor.from(authentication));
    }

    @PatchMapping("/api/v1/courses/{courseId}/archive")
    @PreAuthorize(MANAGER)
    public Course archive(Authentication authentication, @PathVariable int courseId) {
        return service.archive(courseId, CourseActor.from(authentication));
    }
}
