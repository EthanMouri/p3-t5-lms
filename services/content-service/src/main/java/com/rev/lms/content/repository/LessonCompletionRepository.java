package com.rev.lms.content.repository;

import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.List;
import java.util.Objects;

@Repository
public class LessonCompletionRepository {

    private static final String COMPLETION = "lesson_completion";
    private final MongoTemplate mongo;

    public LessonCompletionRepository(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public List<String> completed(int courseId, int userId) {
        // Just as the old SQL query joined module_items, ignore unregistered lesson references.
        Query items = Query.query(Criteria.where("class_id").is(courseId)
                .and("kind").is("LESSON"));
        items.fields().include("lesson_id");

        List<String> registeredLessonIds = mongo.find(items, Document.class, "module_items")
                .stream().map(item -> item.getString("lesson_id"))
                .filter(Objects::nonNull).distinct().toList();
        if (registeredLessonIds.isEmpty()) {
            return List.of();
        }

        Query query = Query.query(Criteria.where("class_id").is(courseId)
                .and("user_id").is(userId).and("lesson_id").in(registeredLessonIds))
                .with(Sort.by("completed_at", "lesson_id"));
        query.fields().include("lesson_id");

        return mongo.find(query, Document.class, COMPLETION)
                .stream().map(document -> document.getString("lesson_id")).toList();
    }

    public boolean isCompleted(int courseId, String lessonId, int userId) {
        return mongo.exists(completionQuery(courseId, lessonId, userId),
                Document.class, COMPLETION);
    }

    /**
     * Returns true only when the requested completion state changes.
     * The future service will use this to avoid duplicate completion events.
     */
    public boolean set(int courseId, String lessonId, int userId, boolean completed) {
        Query query = completionQuery(courseId, lessonId, userId);
        if (!completed) {
            return mongo.remove(query, Document.class, COMPLETION).getDeletedCount() > 0;
        }

        Date now = new Date();
        Update update = new Update()
                .setOnInsert("_id", userId + ":" + lessonId)
                .setOnInsert("user_id", userId)
                .setOnInsert("class_id", courseId)
                .setOnInsert("lesson_id", lessonId)
                .setOnInsert("completed_at", now)
                .setOnInsert("created_at", now)
                .setOnInsert("created_by", userId)
                .set("modified_at", now)
                .set("modified_by", userId);

        UpdateResult result = mongo.upsert(query, update, Document.class, COMPLETION);
        return result.getUpsertedId() != null;
    }

    private Query completionQuery(int courseId, String lessonId, int userId) {
        return Query.query(Criteria.where("class_id").is(courseId)
                .and("lesson_id").is(lessonId).and("user_id").is(userId));
    }

    // Restores the old SQL cascade behavior when a lesson is archived.
    public void deleteForLesson(int courseId, String lessonId) {
        Query query = Query.query(Criteria.where("class_id").is(courseId)
                .and("lesson_id").is(lessonId));
        mongo.remove(query, Document.class, COMPLETION);
    }
}
