package com.rev.lms.content.service;

import com.mongodb.MongoClientSettings;
import com.mongodb.MongoCredential;
import com.mongodb.ServerAddress;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.rev.lms.content.configuration.MongoTransactionConfiguration;
import com.rev.lms.content.dto.response.ModuleItemSummary;
import com.rev.lms.content.dto.response.ModuleSummary;
import com.rev.lms.content.repository.CourseReferenceRepository;
import com.rev.lms.content.repository.LessonCompletionRepository;
import com.rev.lms.content.repository.LessonMongoRepository;
import com.rev.lms.content.repository.ModuleMongoRepository;
import com.rev.lms.content.service.ContentOrganizationService.CourseContext;
import org.bson.Document;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.SimpleMongoClientDatabaseFactory;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RUN_CONTENT_DATABASE_TESTS", matches = "true")
class ContentOrganizationServiceIntegrationTest {

    private static final int AUTHOR_ID = 12;
    private static final int STUDENT_ID = 24;
    private static final List<String> COLLECTIONS = List.of(
            "course_modules", "module_items", "lessons_mongo", "lesson_completion", "course_references");

    private static MongoClient client;
    private static MongoTemplate mongo;
    private static ModuleMongoRepository modules;
    private static LessonMongoRepository lessons;
    private static LessonCompletionRepository completions;
    private static ContentOrganizationService organization;
    private CourseContext context;
    private boolean safeToClean;

    @BeforeAll
    static void connect() {
        String password = System.getenv("MONGODB_CONTENT_SERVICE_PASSWORD");
        assertNotNull(password);
        assertFalse(password.isBlank());
        MongoClientSettings.Builder builder = MongoClientSettings.builder()
                .applyToClusterSettings(cluster -> cluster.hosts(
                        List.of(new ServerAddress("127.0.0.1", 27019))))
                .credential(MongoCredential.createCredential("content_service", "content_db", password.toCharArray()));
        MongoTransactionConfiguration configuration = new MongoTransactionConfiguration();
        configuration.contentReplicaSetConnection().customize(builder);
        client = MongoClients.create(builder.build());
        var factory = new SimpleMongoClientDatabaseFactory(client, "content_db");
        mongo = new MongoTemplate(factory);
        modules = new ModuleMongoRepository(mongo);
        lessons = new LessonMongoRepository(mongo);
        completions = new LessonCompletionRepository(mongo);
        organization = new ContentOrganizationService(modules, lessons, completions,
                new CourseReferenceRepository(mongo), configuration.mongoTransactionManager(factory), org.mockito.Mockito.mock(com.rev.lms.content.repository.ContentOutboxRepository.class));
    }

    @BeforeEach
    void fixture() {
        safeToClean = false;
        context = new CourseContext(ThreadLocalRandom.current().nextInt(1_000_000_000, 2_000_000_000),
                "DRAFT", AUTHOR_ID);
        for (String collection : COLLECTIONS) {
            assertFalse(mongo.exists(courseQuery(), Document.class, collection),
                    "Unexpected existing records for temporary test course");
        }
        safeToClean = true;
    }

    @AfterEach
    void cleanup() {
        if (safeToClean) {
            for (String collection : COLLECTIONS) {
                mongo.remove(courseQuery(), Document.class, collection);
            }
        }
    }

    @AfterAll
    static void disconnect() {
        if (client != null) client.close();
    }

    @Test
    void createsRenamesReordersAndDeletesEmptyModules() {
        var first = organization.createModule(context, " First ");
        var second = organization.createModule(context, "Second");
        var third = organization.createModule(context, "Third");
        assertEquals("First", modules.findModule(context.courseId(), first.id()).orElseThrow().name());
        organization.renameModule(context, second.id(), "Renamed");
        organization.reorderModules(context, List.of(third.id(), first.id(), second.id()));
        assertEquals(List.of(third.id(), first.id(), second.id()), moduleIds());
        assertEquals(List.of(0, 1, 2), modules.findModules(context.courseId()).stream()
                .map(ModuleSummary::position).toList());
        organization.deleteModule(context, first.id());
        assertEquals(List.of(third.id(), second.id()), moduleIds());
        assertEquals(List.of(0, 1), modules.findModules(context.courseId()).stream()
                .map(ModuleSummary::position).toList());
        assertEquals("Renamed", modules.findModule(context.courseId(), second.id()).orElseThrow().name());
    }

    @Test
    void invalidAndStaleModuleOrdersDoNotChangeStoredOrder() {
        var first = organization.createModule(context, "First");
        var second = organization.createModule(context, "Second");
        assertStatus(HttpStatus.BAD_REQUEST, () -> organization.createModule(context, " "));
        assertStatus(HttpStatus.CONFLICT, () -> organization.reorderModules(context, List.of(first.id())));
        assertStatus(HttpStatus.CONFLICT, () -> organization.reorderModules(context, List.of(first.id(), first.id())));
        assertStatus(HttpStatus.BAD_REQUEST, () -> organization.reorderModules(context, null));
        assertEquals(List.of(first.id(), second.id()), moduleIds());
    }

    @Test
    void createsAndPublishesLessonsAndPreservesOriginalDraftVersionRules() {
        var module = organization.createModule(context, "Module");
        var created = organization.createLesson(context, module.id(), content("First version"), false);
        assertEquals("Module", created.moduleName());
        assertEquals(1, created.version());
        assertNull(created.published());
        assertEquals(module.id(), modules.findLessonModule(context.courseId(), created.id()).orElseThrow());
        assertTrue(lessons.findPublished(context.courseId(), created.id()).isEmpty());

        var published = organization.saveLesson(context, created.id(), content("Published"), true, 1);
        assertEquals(2, published.version());
        assertEquals("Published", published.published().get("name"));
        var draft = organization.saveLesson(context, created.id(), content("Draft changes"), false, 2);
        assertEquals("Draft changes", draft.draft().get("name"));
        assertEquals("Published", draft.published().get("name"));
        long revision = mongo.findOne(courseQuery(), Document.class, "course_references")
                .get("organization_revision", Number.class).longValue();
        assertStatus(HttpStatus.CONFLICT, () -> organization.saveLesson(
                context, created.id(), content("Stale"), true, 1));
        assertEquals(revision, mongo.findOne(courseQuery(), Document.class, "course_references")
                .get("organization_revision", Number.class).longValue());
        assertEquals(3, organization.loadEditor(context, created.id()).version());
    }

    @Test
    void rejectsInvalidContentWithoutRegisteringOrCreatingLesson() {
        var module = organization.createModule(context, "Module");
        assertStatus(HttpStatus.BAD_REQUEST, () ->
                organization.createLesson(context, module.id(), Map.of("name", "Invalid"), true));
        assertTrue(modules.findItems(context.courseId()).isEmpty());
        assertFalse(mongo.exists(courseQuery(), Document.class, "lessons_mongo"));
    }

    @Test
    void nonemptyModuleCannotBeDeleted() {
        var module = organization.createModule(context, "Module");
        var lesson = organization.createLesson(context, module.id(), content("Lesson"), true);
        assertStatus(HttpStatus.CONFLICT, () -> organization.deleteModule(context, module.id()));
        assertTrue(modules.findModule(context.courseId(), module.id()).isPresent());
        assertTrue(lessons.findPublished(context.courseId(), lesson.id()).isPresent());
    }

    @Test
    void reordersMixedLessonAndAssessmentItemsWithoutChangingIdentities() {
        var module = organization.createModule(context, "Module");
        var lesson = organization.createLesson(context, module.id(), content("Lesson"), true);
        String assessmentItemId = UUID.randomUUID().toString();
        // Synthetic reference only; no access to another service's database.
        mongo.insert(new Document("_id", assessmentItemId)
                .append("item_id", assessmentItemId).append("class_id", context.courseId())
                .append("module_id", module.id()).append("kind", "ASSESSMENT")
                .append("lesson_id", null).append("assessment_id", context.courseId())
                .append("position", 1), "module_items");
        var initial = modules.findItems(context.courseId());
        String lessonItemId = initial.getFirst().id();
        organization.reorderItems(context, module.id(), List.of(assessmentItemId, lessonItemId));
        assertEquals(List.of(assessmentItemId, lessonItemId), itemIds());
        assertEquals(lesson.id(), modules.findItems(context.courseId()).getLast().lessonId());
        assertStatus(HttpStatus.CONFLICT, () -> organization.reorderItems(
                context, module.id(), List.of(lessonItemId)));
        assertStatus(HttpStatus.CONFLICT, () -> organization.deleteModule(context, module.id()));
    }

    @Test
    void movingLessonUpdatesBothCollectionsAndNormalizesPositions() {
        var source = organization.createModule(context, "Source");
        var target = organization.createModule(context, "Target");
        var first = organization.createLesson(context, source.id(), content("Lesson A"), true);
        var second = organization.createLesson(context, source.id(), content("Lesson B"), true);
        var third = organization.createLesson(context, target.id(), content("Lesson C"), true);
        String movingItemId = modules.findItems(context.courseId()).stream()
                .filter(item -> first.id().equals(item.lessonId())).findFirst().orElseThrow().id();

        organization.moveLesson(context, first.id(), source.id(), target.id(), 0);
        assertEquals(target.id(), modules.findLessonModule(context.courseId(), first.id()).orElseThrow());
        assertEquals(target.id(), lessons.findForChange(context.courseId(), first.id()).getString("module_id"));
        var items = modules.findItems(context.courseId());
        var sourceItems = items.stream().filter(item -> source.id().equals(item.moduleId())).toList();
        var targetItems = items.stream().filter(item -> target.id().equals(item.moduleId())).toList();
        assertEquals(List.of(second.id()), sourceItems.stream().map(ModuleItemSummary::lessonId).toList());
        assertEquals(List.of(first.id(), third.id()), targetItems.stream().map(ModuleItemSummary::lessonId).toList());
        assertEquals(List.of(0), sourceItems.stream().map(ModuleItemSummary::position).toList());
        assertEquals(List.of(0, 1), targetItems.stream().map(ModuleItemSummary::position).toList());
        assertEquals(movingItemId, targetItems.getFirst().id());

        organization.moveLesson(context, first.id(), target.id(), target.id(), 2);
        assertEquals(List.of(third.id(), first.id()),
                modules.findItems(context.courseId()).stream()
                        .filter(item -> target.id().equals(item.moduleId()))
                        .map(ModuleItemSummary::lessonId).toList());
        assertStatus(HttpStatus.CONFLICT, () -> organization.moveLesson(
                context, first.id(), source.id(), target.id(), null));
    }

    @Test
    void deletingLessonArchivesContentRemovesProgressAndReordersRemainingItems() {
        var module = organization.createModule(context, "Module");
        var first = organization.createLesson(context, module.id(), content("First"), true);
        var second = organization.createLesson(context, module.id(), content("Second"), true);
        assertTrue(completions.set(context.courseId(), first.id(), STUDENT_ID, true));

        organization.deleteLesson(context, first.id());
        assertTrue(lessons.findPublished(context.courseId(), first.id()).isEmpty());
        assertTrue(modules.findLessonModule(context.courseId(), first.id()).isEmpty());
        assertFalse(completions.isCompleted(context.courseId(), first.id(), STUDENT_ID));
        assertNotNull(mongo.findOne(Query.query(Criteria.where("_id").is(first.id())),
                Document.class, "lessons_mongo").getDate("deleted_at"));
        assertEquals(second.id(), modules.findItems(context.courseId()).getFirst().lessonId());
        assertEquals(0, modules.findItems(context.courseId()).getFirst().position());
    }

    @Test
    void courseReferenceRevisionProtectsOrderWithoutOverwritingExistingStatus() {
        var module = organization.createModule(context, "First");
        Document before = mongo.findOne(courseQuery(), Document.class, "course_references");
        assertNotNull(before);
        assertEquals("DRAFT", before.getString("course_status"));
        long initialRevision = before.get("organization_revision", Number.class).longValue();
        organization.renameModule(new CourseContext(context.courseId(), "PUBLISHED", AUTHOR_ID),
                module.id(), "Renamed");
        Document after = mongo.findOne(courseQuery(), Document.class, "course_references");
        assertNotNull(after);
        assertEquals("DRAFT", after.getString("course_status"));
        assertEquals(initialRevision + 1, after.get("organization_revision", Number.class).longValue());
        assertStatus(HttpStatus.CONFLICT, () -> organization.createModule(
                new CourseContext(context.courseId(), "ARCHIVED", AUTHOR_ID), "Archived"));
    }

    private Query courseQuery() {
        return Query.query(Criteria.where("class_id").is(context.courseId()));
    }

    private List<String> moduleIds() {
        return modules.findModules(context.courseId()).stream().map(ModuleSummary::id).toList();
    }

    private List<String> itemIds() {
        return modules.findItems(context.courseId()).stream().map(ModuleItemSummary::id).toList();
    }

    private static Map<String, Object> content(String name) {
        return Map.of("name", name, "learningObjectives", List.of("Explain the topic"),
                "description", Map.of("type", "doc", "content", List.of(
                        Map.of("type", "paragraph", "content", List.of(
                                Map.of("type", "text", "text", "Example lesson explanation."))))));
    }

    private static void assertStatus(HttpStatus status, Runnable action) {
        assertEquals(status, assertThrows(ResponseStatusException.class, action::run).getStatusCode());
    }
}
