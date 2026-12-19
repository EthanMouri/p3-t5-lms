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

    /** Rejects edits if an archive event arrived after the HTTP permission check. */
    public void lockEditableCourse(int courseId, String verifiedCourseStatus) {
        lockCourse(courseId, verifiedCourseStatus);
        Document stored = mongo.findOne(Query.query(Criteria.where("class_id").is(courseId)),
                Document.class, COURSES);
        if (stored != null && "ARCHIVED".equals(stored.getString("course_status"))) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT, "An archived course cannot be changed.");
        }
    }

    /** Uses the same transaction lock as progress and organization; older events cannot reverse newer ones. */
    public void applyCourseEvent(int courseId, String status, java.time.Instant occurredAt, String eventId) {
        lockCourse(courseId, status);
        Query query = Query.query(Criteria.where("class_id").is(courseId));
        Document stored = mongo.findOne(query, Document.class, COURSES);
        if (stored == null) throw new IllegalStateException("Course reference missing after write.");
        Date previous = stored.getDate("last_course_event_at");
        Date incoming = Date.from(occurredAt);
        if (previous != null && (incoming.before(previous) ||
                (incoming.equals(previous) && "ARCHIVED".equals(stored.getString("course_status"))
                        && !"ARCHIVED".equals(status)))) {
            return;
        }
        mongo.updateFirst(query, new Update().set("course_status", status).set("synced_at", new Date())
                .set("last_course_event_at", incoming).set("last_course_event_id", eventId),
                Document.class, COURSES);
    }
}
