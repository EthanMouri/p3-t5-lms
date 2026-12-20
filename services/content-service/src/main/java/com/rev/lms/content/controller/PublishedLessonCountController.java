package com.rev.lms.content.controller;

import com.rev.lms.content.repository.ModuleMongoRepository;
import com.rev.lms.content.repository.LessonMongoRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.*;

@RestController
public class PublishedLessonCountController {
    private final ModuleMongoRepository modules;
    private final LessonMongoRepository lessons;
    public PublishedLessonCountController(ModuleMongoRepository modules, LessonMongoRepository lessons) {
        this.modules=modules; this.lessons=lessons;
    }

    // Counts published lessons only, never reveals draft content or learner progress.
    @GetMapping("/api/v1/content/published-lesson-counts")
    @PreAuthorize("isAuthenticated()")
    public Map<Integer,Integer> counts(@RequestParam List<Integer> courseIds) {
        if (courseIds.size()>100 || courseIds.stream().anyMatch(id -> id<1))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Supply up to 100 positive course IDs");
        var result=new LinkedHashMap<Integer,Integer>();
        for (int id:new LinkedHashSet<>(courseIds)) {
            var ids=modules.findItems(id).stream()
                    .filter(item -> "LESSON".equalsIgnoreCase(item.kind()) && item.lessonId()!=null)
                    .map(item -> item.lessonId()).distinct().toList();
            result.put(id,lessons.findPublishedTitles(id,ids).size());
        }
        return result;
    }
}
