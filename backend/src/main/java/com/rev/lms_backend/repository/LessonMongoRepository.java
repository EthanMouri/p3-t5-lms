/** Reads published lesson snapshots from the existing lessons_mongo collection. */
package com.rev.lms_backend.repository;

import com.mongodb.ConnectionString;
import com.mongodb.MongoException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import jakarta.annotation.PreDestroy;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.in;
import static com.mongodb.client.model.Projections.include;

/** Uses the same URI setting as Module 4 without changing its private Mongo client. */
@Repository
public class LessonMongoRepository {
    private final MongoClient client;
    private final MongoCollection<Document> lessons;
    private final MongoCollection<Document> assessments;

    /** Creates a managed client; a blank URI leaves other modules able to start. */
    @Autowired
    public LessonMongoRepository(@Value("${lms.mongo.uri:}") String uri) {
        if (uri.isBlank()) {
            client = null;
            lessons = null;
            assessments = null;
        } else {
            ConnectionString connection = new ConnectionString(uri);
            client = MongoClients.create(connection);
            String database = connection.getDatabase();
            var store = client.getDatabase(database == null ? "lms_content" : database);
            lessons = store.getCollection("lessons_mongo");
            assessments = store.getCollection("assessments_mongo");
        }
    }

    /** Allows a collection substitute in repository unit tests, without opening a client. */
    LessonMongoRepository(MongoCollection<Document> lessons) {
        this.client = null;
        this.lessons = lessons;
        this.assessments = null;
    }

    /** Fetches only published titles for SQL-registered lessons, using one Mongo query. */
    public Map<String, String> findPublishedTitles(int courseId, List<String> lessonIds) {
        if (lessonIds.isEmpty()) return Map.of();
        requireConfigured();
        try {
            List<Document> documents = lessons.find(and(eq("class_id", courseId), in("_id", lessonIds), eq("deleted_at", null)))
                .projection(include("_id", "published.name")).into(new ArrayList<>());
            Map<String, String> titles = new LinkedHashMap<>();
            for (Document document : documents) {
                Document published = document.get("published", Document.class);
                if (published != null && published.get("name") instanceof String name && !name.isBlank()) {
                    titles.put(document.getString("_id"), name);
                }
            }
            return titles;
        } catch (MongoException error) {
            throw unavailable();
        }
    }

    /** Fetches creation timestamps for the course's listed lessons in one Mongo query. */
    public Map<String, Instant> findCreationDates(int courseId, List<String> lessonIds) {
        if (lessonIds.isEmpty()) return Map.of();
        requireConfigured();
        try {
            List<Document> documents = lessons.find(and(eq("class_id", courseId), in("_id", lessonIds), eq("deleted_at", null)))
                .projection(include("_id", "created_at")).into(new ArrayList<>());
            Map<String, Instant> dates = new LinkedHashMap<>();
            for (Document document : documents) {
                java.util.Date createdAt = document.getDate("created_at");
                if (createdAt != null) dates.put(document.getString("_id"), createdAt.toInstant());
            }
            return dates;
        } catch (MongoException error) {
            throw unavailable();
        }
    }

    /** Fetches a published snapshot for the matching course and ID; never fetches draft. */
    public Optional<Map<String, Object>> findPublished(int courseId, String lessonId) {
        requireConfigured();
        try {
            Document document = lessons.find(and(eq("_id", lessonId), eq("class_id", courseId), eq("deleted_at", null)))
                .projection(include("published")).first();
            if (document == null) return Optional.empty();
            Document published = document.get("published", Document.class);
            if (published == null || !(published.get("name") instanceof String name) || name.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(new LinkedHashMap<>(published));
        } catch (MongoException error) {
            throw unavailable();
        }
    }

    /** Reports missing Mongo configuration only when this feature is used. */
    private void requireConfigured() {
        if (lessons == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Set LMS_MONGO_URI to enable lesson storage.");
        }
    }

    /** Returns a readable failure without disclosing connection credentials. */
    private ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Lesson storage is unavailable.");
    }

    /** Closes this feature's client when Spring stops, without affecting Module 4's client. */
    @PreDestroy
    public void close() { if (client != null) client.close(); }
    /** Loads draft titles for management mode without returning full lesson bodies. */
    public Map<String, String> findDraftTitles(int courseId, List<String> lessonIds) {
        if (lessonIds.isEmpty()) return Map.of();
        requireConfigured();
        try {
            List<Document> documents = lessons.find(and(eq("class_id", courseId), in("_id", lessonIds), eq("deleted_at", null)))
                .projection(include("_id", "draft.name")).into(new ArrayList<>());
            Map<String, String> titles = new LinkedHashMap<>();
            for (Document document : documents) {
                Document draft = document.get("draft", Document.class);
                if (draft != null && draft.get("name") instanceof String name) titles.put(document.getString("_id"), name);
            }
            return titles;
        } catch (MongoException error) { throw unavailable(); }
    }

    /** Reads editor snapshots after the service has checked management permission. */
    public Document findEditable(int courseId, String lessonId) {
        requireConfigured();
        try {
            return lessons.find(and(eq("_id", lessonId), eq("class_id", courseId), eq("deleted_at", null)))
                .projection(include("_id", "draft", "published", "version")).first();
        } catch (MongoException error) { throw unavailable(); }
    }

    /** Initializes required audit fields from the server clock and authenticated user. */
    public Document insertLesson(int courseId, String moduleId, String lessonId,
                                 Map<String, Object> content, boolean publish, int authorId) {
        requireConfigured();
        java.util.Date now = new java.util.Date();
        Document document = new Document("_id", lessonId).append("schema_version", 1)
            .append("class_id", courseId).append("module_id", moduleId).append("version", 1)
            .append("draft", new Document(content)).append("published", publish ? new Document(content) : null)
            .append("created_at", now).append("created_by", authorId)
            .append("modified_at", null).append("modified_by", null);
        try { lessons.insertOne(document); return document; }
        catch (MongoException error) { throw unavailable(); }
    }

    /** Atomically changes content, version, and modification audit values; creation fields stay intact. */
    public Document saveLesson(int courseId, String lessonId, long expectedVersion,
                               Map<String, Object> content, boolean publish, int authorId) {
        requireConfigured();
        Document values = new Document("draft", new Document(content))
            .append("modified_at", new java.util.Date()).append("modified_by", authorId);
        if (publish) values.append("published", new Document(content));
        try {
            Document saved = lessons.findOneAndUpdate(
                and(eq("_id", lessonId), eq("class_id", courseId), eq("version", expectedVersion), eq("deleted_at", null)),
                new Document("$set", values).append("$inc", new Document("version", 1)),
                new com.mongodb.client.model.FindOneAndUpdateOptions()
                    .returnDocument(com.mongodb.client.model.ReturnDocument.AFTER));
            if (saved == null) throw new ResponseStatusException(HttpStatus.CONFLICT,
                "This lesson changed since you opened it. Reload before saving.");
            return saved;
        } catch (MongoException error) { throw unavailable(); }
    }

    /** Computes status in Mongo while returning only small title/status records over the wire. */
    public Map<String, com.rev.lms_backend.dto.response.LessonListingSummary> findEditorSummaries(int courseId, List<String> lessonIds) {
        if (lessonIds.isEmpty()) return Map.of();
        requireConfigured();
        Document noPublication = new Document("$eq", java.util.Arrays.asList(
            new Document("$ifNull", java.util.Arrays.asList("$published", null)), null));
        Document sameContent = new Document("$eq", List.of("$draft", "$published"));
        Document status = new Document("$cond", List.of(noPublication, "Draft",
            new Document("$cond", List.of(sameContent, "Published", "Draft changes"))));
        List<Document> pipeline = List.of(
            new Document("$match", new Document("class_id", courseId).append("_id", new Document("$in", lessonIds)).append("deleted_at", null)),
            new Document("$project", new Document("_id", 1).append("title", "$draft.name").append("status", status)));
        try {
            List<Document> documents = lessons.aggregate(pipeline).into(new ArrayList<>());
            Map<String, com.rev.lms_backend.dto.response.LessonListingSummary> result = new LinkedHashMap<>();
            for (Document document : documents) {
                if (document.get("title") instanceof String title && !title.isBlank())
                    result.put(document.getString("_id"), new com.rev.lms_backend.dto.response.LessonListingSummary(title, document.getString("status")));
            }
            return result;
        } catch (MongoException error) { throw unavailable(); }
    }

    /** Protects nonempty modules, including assessment references not yet registered in SQL items. */
    public boolean hasActiveModuleContent(int courseId, String moduleId) {
        requireConfigured();
        if (assessments == null) throw unavailable();
        try {
            boolean lessonExists = lessons.find(and(eq("class_id", courseId), eq("module_id", moduleId), eq("deleted_at", null)))
                .projection(include("_id")).first() != null;
            boolean assessmentExists = assessments.find(and(eq("class_id", courseId), eq("module_id", moduleId), eq("deleted_at", null)))
                .projection(include("_id")).first() != null;
            return lessonExists || assessmentExists;
        } catch (MongoException error) { throw unavailable(); }
    }

    /** Reads a full snapshot for a reversible manager operation, never for a student response. */
    public Document findForChange(int courseId, String lessonId) {
        requireConfigured();
        try { return lessons.find(and(eq("_id", lessonId), eq("class_id", courseId), eq("deleted_at", null))).first(); }
        catch (MongoException error) { throw unavailable(); }
    }

    /** Keeps the Mongo location copy aligned with SQL without publishing draft text. */
    public void moveLesson(int courseId, String lessonId, long version, String targetId, int authorId) {
        changeMetadata(courseId, lessonId, version, new Document("module_id", targetId), authorId);
    }

    /** Hides and retains a deleted lesson document so its content is recoverable. */
    public void archiveLesson(int courseId, String lessonId, long version, int authorId) {
        changeMetadata(courseId, lessonId, version, new Document("deleted_at", new java.util.Date()).append("deleted_by", authorId), authorId);
    }

    /** Atomically changes manager metadata and audit values while preserving both content snapshots. */
    private void changeMetadata(int courseId, String lessonId, long version, Document values, int authorId) {
        requireConfigured();
        values.append("modified_at", new java.util.Date()).append("modified_by", authorId);
        try {
            Document result = lessons.findOneAndUpdate(and(eq("_id", lessonId), eq("class_id", courseId), eq("version", version), eq("deleted_at", null)),
                new Document("$set", values).append("$inc", new Document("version", 1)),
                new com.mongodb.client.model.FindOneAndUpdateOptions().returnDocument(com.mongodb.client.model.ReturnDocument.AFTER));
            if (result == null) throw new ResponseStatusException(HttpStatus.CONFLICT, "This lesson changed. Reload before moving or deleting it.");
        } catch (MongoException error) { throw unavailable(); }
    }

    /** Compensates a failed SQL operation only if no newer Mongo edit has replaced our change. */
    public boolean restoreAfterSqlFailure(int courseId, String lessonId, long changedVersion, Document snapshot) {
        requireConfigured();
        try {
            return lessons.replaceOne(and(eq("_id", lessonId), eq("class_id", courseId), eq("version", changedVersion)), snapshot).getMatchedCount() == 1;
        } catch (MongoException error) { throw unavailable(); }
    }

}
