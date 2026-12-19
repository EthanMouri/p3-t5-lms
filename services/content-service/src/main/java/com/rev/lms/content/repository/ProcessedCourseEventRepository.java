package com.rev.lms.content.repository;

import java.util.Date;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

/** Deduplication and course projection are committed together, before Kafka acknowledges the record. */
@Repository
public class ProcessedCourseEventRepository {
    private static final String COLLECTION = "processed_events";
    private static final String CONSUMER = "content-service";
    private final MongoTemplate mongo;

    public ProcessedCourseEventRepository(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public boolean alreadyProcessed(String eventId) {
        return mongo.exists(Query.query(Criteria.where("event_id").is(eventId)
                .and("consumer_name").is(CONSUMER)), Document.class, COLLECTION);
    }

    public void record(String eventId, int courseId) {
        mongo.insert(new Document("_id", CONSUMER + ":" + eventId).append("event_id", eventId)
                .append("consumer_name", CONSUMER).append("course_id", courseId)
                .append("processed_at", new Date()), COLLECTION);
    }
}
