package com.rev.lms.course.service;

import com.rev.lms.course.dto.CoursePage;
import com.rev.lms.course.dto.CourseRequest;
import com.rev.lms.course.events.CourseEvents;
import com.rev.lms.course.model.Course;
import com.rev.lms.course.model.CourseStatus;
import com.rev.lms.course.repository.CourseRepository;
import com.rev.lms.course.repository.CourseRepository.Sort;
import com.rev.lms.course.security.CourseActor;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CourseService {
    private static final Map<String, Sort> SORTS = Map.of(
        "title,asc", Sort.TITLE_ASC, "title,desc", Sort.TITLE_DESC,
        "publishedat,asc", Sort.PUBLISHED_ASC, "publishedat,desc", Sort.PUBLISHED_DESC,
        "startdate,asc", Sort.START_ASC, "startdate,desc", Sort.START_DESC,
        "durationhours,asc", Sort.DURATION_ASC, "durationhours,desc", Sort.DURATION_DESC,
        "id,asc", Sort.ID_ASC, "id,desc", Sort.ID_DESC);
    private final CourseRepository courses;
    private final CourseEvents events;
    public CourseService(CourseRepository courses, CourseEvents events) {
        this.courses = courses;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public Course get(int id, CourseActor actor) {
        requirePositive(id);
        Course course = courses.find(id).orElseThrow(CourseService::notFound);
        if (course.courseStatus() != CourseStatus.PUBLISHED && !actor.manages(course.teacherId())) {
            throw CourseActor.forbidden();
        }
        return course;
    }

    @Transactional(readOnly = true)
    public List<Course> published() { return courses.published(); }

    @Transactional(readOnly = true)
    public List<Course> publishedOrArchived() { return courses.publishedOrArchived(); }

    @Transactional(readOnly = true)
    public List<Course> owned(CourseActor actor) {
        actor.requireManager();
        return courses.owned(actor.userId());
    }

    @Transactional(readOnly = true)
    public List<Course> manageable(CourseActor actor) {
        actor.requireManager();
        return actor.role() == CourseActor.Role.ADMIN ? courses.all() : courses.owned(actor.userId());
    }

    @Transactional(readOnly = true)
    public List<String> categories() { return courses.categories(); }

    @Transactional(readOnly = true)
    public CoursePage search(String keyword, String category, String level, String sort, int page, int size) {
        if (page < 0 || size < 1 || size > 100) throw bad("Page must be nonnegative and size must be 1 to 100.");
        Sort order = SORTS.get(sort.toLowerCase(Locale.ROOT));
        if (order == null) throw bad("Invalid sort. Use title, publishedAt, startDate, durationHours or id with asc or desc.");
        return courses.search(keyword.strip(), category.strip(), level.strip(), order, page, size);
    }

    /** Versioned clients create a draft; legacy React has no publish button, so it publishes on creation. */
    @Transactional
    public Course create(CourseActor actor, CourseRequest request, boolean legacyPublish, String instructorName) {
        actor.requireManager();
        validateDates(request);
        int id = courses.insert(request, actor.userId(), instructorName);
        if (legacyPublish) {
            courses.publish(id, actor.userId());
            Course course = required(id);
            events.lifecycle(course, "CoursePublished");
            return course;
        }
        return required(id);
    }

    @Transactional
    public Course update(int id, CourseActor actor, CourseRequest request) {
        Course course = lockManaged(id, actor);
        if (course.courseStatus() == CourseStatus.ARCHIVED) throw conflict("Archived courses cannot be edited.");
        validateDates(request);
        courses.update(id, actor.userId(), request);
        return required(id);
    }

    @Transactional
    public Course publish(int id, CourseActor actor) {
        Course course = lockManaged(id, actor);
        if (course.courseStatus() != CourseStatus.DRAFT) throw conflict("Only draft courses can be published.");
        courses.publish(id, actor.userId());
        Course updated = required(id);
        events.lifecycle(updated, "CoursePublished");
        return updated;
    }

    @Transactional
    public Course archive(int id, CourseActor actor) {
        Course course = lockManaged(id, actor);
        if (course.courseStatus() != CourseStatus.PUBLISHED) throw conflict("Only published courses can be archived.");
        courses.archive(id, actor.userId());
        Course updated = required(id);
        events.lifecycle(updated, "CourseArchived");
        return updated;
    }

    private Course lockManaged(int id, CourseActor actor) {
        actor.requireManager();
        requirePositive(id);
        Course course = courses.lock(id).orElseThrow(CourseService::notFound);
        actor.requireOwner(course.teacherId());
        return course;
    }

    private Course required(int id) {
        return courses.find(id).orElseThrow(CourseService::notFound);
    }

    private static void validateDates(CourseRequest request) {
        if (request.endDate().isBefore(request.startDate())) throw bad("End date must not be before the start date.");
    }

    private static void requirePositive(int id) {
        if (id <= 0) throw bad("Course ID must be positive.");
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found.");
    }
}
