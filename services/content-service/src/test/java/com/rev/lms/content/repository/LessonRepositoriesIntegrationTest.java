package com.rev.lms.content.repository;

import com.mongodb.MongoClientSettings;
import com.mongodb.MongoCredential;
import com.mongodb.ServerAddress;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import org.bson.Document;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RUN_CONTENT_DATABASE_TESTS", matches = "true")
class LessonRepositoriesIntegrationTest {

    private static final int COURSE_ID = Integer.MAX_VALUE;
    private static final int USER_ID = Integer.MAX_VALUE;
    private static final int OTHER_USER = Integer.MAX_VALUE - 1;
    private static final int OTHER_COURSE = Integer.MAX_VALUE - 1;
    private static final int AUTHOR_ID = 12;

    private static MongoClient client;
    private static MongoDatabase database;
    private static LessonMongoRepository lessons;
    private static LessonCompletionRepository completions;
    private String moduleId;
    private String lessonId;
    private String itemId;
    private String unregisteredLessonId;

    @BeforeAll
    static void connect() {
        String password = System.getenv("MONGODB_CONTENT_SERVICE_PASSWORD");
        assertNotNull(password);
        assertFalse(password.isBlank());

        MongoClientSettings settings = MongoClientSettings.builder()
                .applyToClusterSettings(builder ->
                        builder.mode(com.mongodb.connection.ClusterConnectionMode.SINGLE)
                                .requiredReplicaSetName("content-replica-set").hosts(List.of(new ServerAddress("127.0.0.1", 27019))))
                .credential(MongoCredential.createCredential(
                        "content_service", "content_db", password.toCharArray()))
                .build();

        client = MongoClients.create(settings);
        database = client.getDatabase("content_db");
        MongoTemplate mongo = new MongoTemplate(client, "content_db");
        lessons = new LessonMongoRepository(mongo);
        completions = new LessonCompletionRepository(mongo);
    }

    @BeforeEach
    void fixture() {
        // Generate fresh IDs so these tests cannot overwrite existing development data.
        moduleId = UUID.randomUUID().toString();
        lessonId = UUID.randomUUID().toString();
        itemId = UUID.randomUUID().toString();
        unregisteredLessonId = UUID.randomUUID().toString();

        database.getCollection("course_modules").insertOne(new Document("_id", moduleId)
                .append("module_id", moduleId).append("class_id", COURSE_ID)
                .append("name", "Temporary module test").append("position", 0)
                .append("created_by", AUTHOR_ID).append("created_at", new Date()));
        database.getCollection("module_items").insertOne(new Document("_id", itemId)
                .append("item_id", itemId).append("class_id", COURSE_ID)
                .append("module_id", moduleId).append("kind", "LESSON")
                .append("lesson_id", lessonId).append("assessment_id", null).append("position", 0));
    }

    @AfterEach
    void removeOnlyTestRecords() {
        if (database == null || lessonId == null) {
            return;
        }

        database.getCollection("lesson_completion").deleteMany(Filters.in("_id", List.of(
                USER_ID + ":" + lessonId, OTHER_USER + ":" + lessonId,
                USER_ID + ":" + unregisteredLessonId, OTHER_USER + ":" + unregisteredLessonId)));
        database.getCollection("module_items").deleteOne(Filters.eq("_id", itemId));
        database.getCollection("lessons_mongo").deleteOne(Filters.eq("_id", lessonId));
        database.getCollection("course_modules").deleteOne(Filters.eq("_id", moduleId));
    }

    @AfterAll
    static void disconnect() {
        if (client != null) {
            client.close();
        }
    }

    @Test
    void unpublishedLessonIsDraftOnlyAndHasServerAuditFields() {
        Document created = lessons.insertLesson(COURSE_ID, moduleId, lessonId,
                Map.of("name", "Draft lesson"), false, AUTHOR_ID);

        assertEquals(AUTHOR_ID, created.getInteger("created_by"));
        assertNotNull(created.getDate("created_at"));
        assertEquals(1, created.get("version", Number.class).intValue());
        assertTrue(created.containsKey("modified_at"));
        assertTrue(created.containsKey("modified_by"));
        assertTrue(lessons.findPublished(COURSE_ID, lessonId).isEmpty());
        assertEquals("Draft lesson", lessons.findDraftTitles(COURSE_ID, List.of(lessonId)).get(lessonId));
        assertEquals("Draft", lessons.findEditorSummaries(COURSE_ID, List.of(lessonId))
                .get(lessonId).status());
        assertNotNull(lessons.findCreationDates(COURSE_ID, List.of(lessonId)).get(lessonId));
        assertNotNull(lessons.findEditable(COURSE_ID, lessonId));
    }

    @Test
    void draftChangesDoNotReplacePublicationUntilPublished() {
        lessons.insertLesson(COURSE_ID, moduleId, lessonId, Map.of("name", "Original"), true, AUTHOR_ID);

        assertEquals("Published", lessons.findEditorSummaries(COURSE_ID, List.of(lessonId))
                .get(lessonId).status());

        Document draft = lessons.saveLesson(COURSE_ID, lessonId, 1,
                Map.of("name", "Updated draft"), false, AUTHOR_ID);
        assertEquals(2, draft.get("version", Number.class).intValue());
        assertEquals("Original", lessons.findPublished(COURSE_ID, lessonId).orElseThrow().get("name"));
        assertEquals("Draft changes", lessons.findEditorSummaries(COURSE_ID, List.of(lessonId))
                .get(lessonId).status());

        Document published = lessons.saveLesson(COURSE_ID, lessonId, 2,
                Map.of("name", "Updated draft"), true, AUTHOR_ID);
        assertEquals(3, published.get("version", Number.class).intValue());
        assertEquals("Updated draft", lessons.findPublishedTitles(COURSE_ID, List.of(lessonId)).get(lessonId));
        assertEquals("Published", lessons.findEditorSummaries(COURSE_ID, List.of(lessonId))
                .get(lessonId).status());
    }

    @Test
    void outdatedLessonVersionCannotOverwriteNewerContent() {
        lessons.insertLesson(COURSE_ID, moduleId, lessonId, Map.of("name", "Original"), true, AUTHOR_ID);
        lessons.saveLesson(COURSE_ID, lessonId, 1, Map.of("name", "New version"), true, AUTHOR_ID);

        ResponseStatusException conflict = assertThrows(ResponseStatusException.class,
                () -> lessons.saveLesson(COURSE_ID, lessonId, 1,
                        Map.of("name", "Stale edit"), false, AUTHOR_ID));
        assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());
        assertEquals("New version", lessons.findPublished(COURSE_ID, lessonId).orElseThrow().get("name"));
    }

    @Test
    void lessonQueriesAreScopedToCourseAndSkipEmptyBatches() {
        lessons.insertLesson(COURSE_ID, moduleId, lessonId, Map.of("name", "Original"), true, AUTHOR_ID);

        assertTrue(lessons.findPublished(OTHER_COURSE, lessonId).isEmpty());
        assertNull(lessons.findEditable(OTHER_COURSE, lessonId));
        assertNull(lessons.findForChange(OTHER_COURSE, lessonId));
        assertTrue(lessons.findPublishedTitles(OTHER_COURSE, List.of(lessonId)).isEmpty());
        assertTrue(lessons.findEditorSummaries(OTHER_COURSE, List.of(lessonId)).isEmpty());
        assertTrue(lessons.findPublishedTitles(COURSE_ID, List.of()).isEmpty());
        assertTrue(lessons.findCreationDates(COURSE_ID, List.of()).isEmpty());
        assertTrue(lessons.findDraftTitles(COURSE_ID, List.of()).isEmpty());
        assertTrue(lessons.findEditorSummaries(COURSE_ID, List.of()).isEmpty());
    }

    @Test
    void movingPreservesSnapshotsAndArchivingHidesWithoutDeleting() {
        lessons.insertLesson(COURSE_ID, moduleId, lessonId, Map.of("name", "Original"), true, AUTHOR_ID);

        assertTrue(lessons.hasActiveLessonContent(COURSE_ID, moduleId));

        String destination = UUID.randomUUID().toString();
        lessons.moveLesson(COURSE_ID, lessonId, 1, destination, AUTHOR_ID);

        Document moved = lessons.findForChange(COURSE_ID, lessonId);
        assertEquals(destination, moved.getString("module_id"));
        assertEquals(2, moved.get("version", Number.class).intValue());
        assertEquals("Original", lessons.findPublished(COURSE_ID, lessonId).orElseThrow().get("name"));

        lessons.archiveLesson(COURSE_ID, lessonId, 2, AUTHOR_ID);
        assertTrue(lessons.findPublished(COURSE_ID, lessonId).isEmpty());
        assertFalse(lessons.hasActiveLessonContent(COURSE_ID, destination));

        Document archived = database.getCollection("lessons_mongo")
                .find(Filters.eq("_id", lessonId)).first();
        assertNotNull(archived);
        assertNotNull(archived.getDate("deleted_at"));
        assertEquals(AUTHOR_ID, archived.getInteger("deleted_by"));
        assertNotNull(archived.get("published"));
    }

    @Test
    void completionChangesAreIdempotentAndPreserveCreationAuditFields() {
        assertFalse(completions.isCompleted(COURSE_ID, lessonId, USER_ID));
        assertTrue(completions.set(COURSE_ID, lessonId, USER_ID, true));
        Document first = database.getCollection("lesson_completion")
                .find(Filters.eq("_id", USER_ID + ":" + lessonId)).first();
        assertNotNull(first);
        assertEquals(USER_ID, first.getInteger("created_by"));
        assertNotNull(first.getDate("completed_at"));

        assertFalse(completions.set(COURSE_ID, lessonId, USER_ID, true));
        Document repeated = database.getCollection("lesson_completion")
                .find(Filters.eq("_id", USER_ID + ":" + lessonId)).first();
        assertNotNull(repeated);
        assertEquals(first.getDate("completed_at"), repeated.getDate("completed_at"));
        assertEquals(first.getDate("created_at"), repeated.getDate("created_at"));
        assertEquals(List.of(lessonId), completions.completed(COURSE_ID, USER_ID));

        assertTrue(completions.set(COURSE_ID, lessonId, USER_ID, false));
        assertFalse(completions.set(COURSE_ID, lessonId, USER_ID, false));
        assertFalse(completions.isCompleted(COURSE_ID, lessonId, USER_ID));
    }

    @Test
    void completionOnlyReturnsRegisteredLessonsForTheRequestedUserAndCourse() {
        completions.set(COURSE_ID, lessonId, USER_ID, true);
        completions.set(COURSE_ID, lessonId, OTHER_USER, true);
        completions.set(COURSE_ID, unregisteredLessonId, USER_ID, true);

        assertFalse(completions.isCompleted(OTHER_COURSE, lessonId, USER_ID));
        assertEquals(List.of(lessonId), completions.completed(COURSE_ID, USER_ID));
        assertEquals(List.of(lessonId), completions.completed(COURSE_ID, OTHER_USER));
        assertTrue(completions.completed(OTHER_COURSE, USER_ID).isEmpty());

        completions.set(COURSE_ID, lessonId, USER_ID, false);
        assertFalse(completions.isCompleted(COURSE_ID, lessonId, USER_ID));
        assertTrue(completions.isCompleted(COURSE_ID, lessonId, OTHER_USER));
        assertTrue(completions.completed(COURSE_ID, USER_ID).isEmpty());
    }
}
