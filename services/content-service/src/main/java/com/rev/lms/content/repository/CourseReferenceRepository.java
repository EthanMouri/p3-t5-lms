package com.rev.lms.content.repository;

import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.util.Date;

@Repository
public class CourseReferenceRepository {

    private static final String COURSES = "course_references";
    private final MongoTemplate mongo;

    public CourseReferenceRepository(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /**
     * All organization changes write to the same course-scoped document first,
     * inside their transaction, so competing writes cannot both commit stale
     * module or item order. Never overwrite the status of an existing projection.
     * A missing reference can be initialized using a verified Course Service status.
     */
    public void lockCourse(int courseId, String verifiedCourseStatus) {
        Query query = Query.query(Criteria.where("class_id").is(courseId));
        Update update = new Update()
                .setOnInsert("_id", courseId)
                .setOnInsert("class_id", courseId)
                .setOnInsert("course_status", verifiedCourseStatus)
                .setOnInsert("synced_at", new Date())
                .inc("organization_revision", 1);
        mongo.upsert(query, update, Document.class, COURSES);
    }
}
