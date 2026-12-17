/** Applies course permissions before reading or changing the viewer's private lesson completion. */
package com.rev.lms_backend.service;

import com.rev.lms_backend.repository.*;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.List;

@Service
public class LessonCompletionService {
    private final CourseAccessService access;
    private final ModuleSqlRepository modules;
    private final LessonMongoRepository lessons;
    private final LessonCompletionRepository completion;

    public LessonCompletionService(
            CourseAccessService access,
            ModuleSqlRepository modules,
            LessonMongoRepository lessons,
            LessonCompletionRepository completion) {
        this.access = access;
        this.modules = modules;
        this.lessons = lessons;
        this.completion = completion;
    }

    /**
     * Student history and teacher/admin teaching history are both private to the actual account.
     */
    public List<String> list(Principal principal, int course) {
        access.requireReader(principal, course);
        return completion.completed(course, access.requireCurrent(principal).getUserId());
    }

    /** A lesson must still be registered and published; no other user's ID is accepted. */
    public boolean set(Principal principal, int course, String lesson, Boolean value) {
        access.requireReader(principal, course);
        int user = access.requireCurrent(principal).getUserId();
        if (value == null)
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Choose completed or not completed.");
        if (modules.findLessonModule(course, lesson).isEmpty()
                || lessons.findPublished(course, lesson).isEmpty())
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Published lesson not found in this course.");
        completion.set(course, lesson, user, value);
        return value;
    }
}
