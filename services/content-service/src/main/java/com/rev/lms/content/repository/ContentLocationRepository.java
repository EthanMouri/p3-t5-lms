package com.rev.lms.content.repository;

import java.util.Optional;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

/** Resolves globally unique module/lesson UUIDs for the versioned API paths. */
@Repository
public class ContentLocationRepository {
    private final MongoTemplate mongo;

    public ContentLocationRepository(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public Optional<Integer> courseForModule(String moduleId) {
        return findCourse(Query.query(Criteria.where("module_id").is(moduleId)), "course_modules");
    }

    public Optional<Integer> courseForLesson(String lessonId) {
        return findCourse(Query.query(Criteria.where("lesson_id").is(lessonId)
                .and("kind").is("LESSON")), "module_items");
    }

    private Optional<Integer> findCourse(Query query, String collection) {
        query.fields().include("class_id");
        Document result = mongo.findOne(query, Document.class, collection);
        if (result == null) return Optional.empty();
        Number id = result.get("class_id", Number.class);
        if (id == null || id.longValue() < 1 || id.longValue() > Integer.MAX_VALUE) {
            return Optional.empty();
        }
        return Optional.of(id.intValue());
    }
}
