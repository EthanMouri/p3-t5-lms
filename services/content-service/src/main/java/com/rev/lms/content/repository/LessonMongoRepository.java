package com.rev.lms.content.repository;

import com.rev.lms.content.dto.response.LessonListingSummary;
import org.bson.Document;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class LessonMongoRepository {

    private static final String LESSONS = "lessons_mongo";
    private final MongoTemplate mongo;

    public LessonMongoRepository(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public Map<String, String> findPublishedTitles(int courseId, List<String> lessonIds) {
        return findTitles(courseId, lessonIds, "published");
    }

    public Map<String, String> findDraftTitles(int courseId, List<String> lessonIds) {
        return findTitles(courseId, lessonIds, "draft");
    }

    private Map<String, String> findTitles(int courseId, List<String> lessonIds,
                                           String snapshotField) {
        if (lessonIds.isEmpty()) {
            return Map.of();
        }

        Query query = batchQuery(courseId, lessonIds);
        query.fields().include("_id").include(snapshotField + ".name");

        Map<String, String> titles = new LinkedHashMap<>();
        for (Document document : mongo.find(query, Document.class, LESSONS)) {
            Document snapshot = document.get(snapshotField, Document.class);
            if (snapshot != null && snapshot.get("name") instanceof String name
                    && !name.isBlank()) {
                titles.put(document.getString("_id"), name);
            }
        }
        return titles;
    }

    public Map<String, Instant> findCreationDates(int courseId, List<String> lessonIds) {
        if (lessonIds.isEmpty()) {
            return Map.of();
        }

        Query query = batchQuery(courseId, lessonIds);
        query.fields().include("_id").include("created_at");

        Map<String, Instant> dates = new LinkedHashMap<>();
        for (Document document : mongo.find(query, Document.class, LESSONS)) {
            Date createdAt = document.getDate("created_at");
            if (createdAt != null) {
                dates.put(document.getString("_id"), createdAt.toInstant());
            }
        }
        return dates;
    }

    public Optional<Map<String, Object>> findPublished(int courseId, String lessonId) {
        Query query = activeLessonQuery(courseId, lessonId);
        query.fields().include("published");
        Document document = mongo.findOne(query, Document.class, LESSONS);
        if (document == null) {
            return Optional.empty();
        }

        Document published = document.get("published", Document.class);
        if (published == null || !(published.get("name") instanceof String name)
                || name.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new LinkedHashMap<>(published));
    }

    public Document findEditable(int courseId, String lessonId) {
        Query query = activeLessonQuery(courseId, lessonId);
        query.fields().include("_id").include("draft").include("published").include("version");
        return mongo.findOne(query, Document.class, LESSONS);
    }

    public Map<String, LessonListingSummary> findEditorSummaries(int courseId,
                                                                  List<String> lessonIds) {
        if (lessonIds.isEmpty()) {
            return Map.of();
        }

        // Preserve the original publication status logic without fetching entire lesson bodies.
        Document noPublication = new Document("$eq", Arrays.asList(
                new Document("$ifNull", Arrays.asList("$published", null)), null));
        Document sameContent = new Document("$eq", List.of("$draft", "$published"));
        Document status = new Document("$cond", List.of(noPublication, "Draft",
                new Document("$cond", List.of(sameContent, "Published", "Draft changes"))));

        Document match = new Document("$match", batchQuery(courseId, lessonIds).getQueryObject());
        Document project = new Document("$project", new Document("_id", 1)
                .append("title", "$draft.name").append("status", status));
        Aggregation aggregation = Aggregation.newAggregation(
                context -> match, context -> project);

        Map<String, LessonListingSummary> summaries = new LinkedHashMap<>();
        for (Document document : mongo.aggregate(aggregation, LESSONS, Document.class)
                .getMappedResults()) {
            if (document.get("title") instanceof String title && !title.isBlank()) {
                summaries.put(document.getString("_id"),
                        new LessonListingSummary(title, document.getString("status")));
            }
        }
        return summaries;
    }

    public Document insertLesson(int courseId, String moduleId, String lessonId,
                                 Map<String, Object> content, boolean publish, int authorId) {
        Date now = new Date();
        Document lesson = new Document("_id", lessonId)
                .append("schema_version", 1)
                .append("class_id", courseId)
                .append("module_id", moduleId)
                .append("version", 1)
                .append("draft", new Document(content))
                .append("published", publish ? new Document(content) : null)
                .append("created_at", now)
                .append("created_by", authorId)
                .append("modified_at", null)
                .append("modified_by", null);

        // Module item creation will be coordinated in the service's transaction.
        return mongo.insert(lesson, LESSONS);
    }

    public Document saveLesson(int courseId, String lessonId, long expectedVersion,
                               Map<String, Object> content, boolean publish, int authorId) {
        Update update = modification(authorId)
                .set("draft", new Document(content));
        if (publish) {
            update.set("published", new Document(content));
        }

        return updateLesson(courseId, lessonId, expectedVersion, update,
                "This lesson changed since you opened it. Reload before saving.");
    }

    // Only checks lessons owned by this service; assessment checks belong to their owner.
    public boolean hasActiveLessonContent(int courseId, String moduleId) {
        Query query = Query.query(Criteria.where("class_id").is(courseId)
                .and("module_id").is(moduleId).and("deleted_at").is(null));
        return mongo.exists(query, Document.class, LESSONS);
    }

    public Document findForChange(int courseId, String lessonId) {
        return mongo.findOne(activeLessonQuery(courseId, lessonId), Document.class, LESSONS);
    }

    public void moveLesson(int courseId, String lessonId, long expectedVersion,
                           String targetModuleId, int authorId) {
        updateLesson(courseId, lessonId, expectedVersion,
                modification(authorId).set("module_id", targetModuleId),
                "This lesson changed. Reload before moving it.");
    }

    public void archiveLesson(int courseId, String lessonId, long expectedVersion, int authorId) {
        updateLesson(courseId, lessonId, expectedVersion,
                modification(authorId).set("deleted_at", new Date()).set("deleted_by", authorId),
                "This lesson changed. Reload before deleting it.");
    }

    private Document updateLesson(int courseId, String lessonId, long expectedVersion,
                                  Update update, String conflictMessage) {
        Query query = activeLessonQuery(courseId, lessonId)
                .addCriteria(Criteria.where("version").is(expectedVersion));
        Document changed = mongo.findAndModify(query, update,
                FindAndModifyOptions.options().returnNew(true), Document.class, LESSONS);
        if (changed == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, conflictMessage);
        }
        return changed;
    }

    private Update modification(int authorId) {
        return new Update().set("modified_at", new Date())
                .set("modified_by", authorId).inc("version", 1);
    }

    private Query activeLessonQuery(int courseId, String lessonId) {
        return Query.query(Criteria.where("class_id").is(courseId)
                .and("_id").is(lessonId).and("deleted_at").is(null));
    }

    private Query batchQuery(int courseId, List<String> lessonIds) {
        return Query.query(Criteria.where("class_id").is(courseId)
                .and("_id").in(lessonIds).and("deleted_at").is(null));
    }
}
