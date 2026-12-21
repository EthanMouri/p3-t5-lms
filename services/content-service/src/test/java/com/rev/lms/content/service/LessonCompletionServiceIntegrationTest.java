package com.rev.lms.content.service;

import com.mongodb.MongoClientSettings;
import com.mongodb.MongoCredential;
import com.mongodb.ServerAddress;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.rev.lms.content.client.CourseServiceClient.CourseDetails;
import com.rev.lms.content.configuration.MongoTransactionConfiguration;
import com.rev.lms.content.repository.ContentLocationRepository;
import com.rev.lms.content.repository.ContentOutboxRepository;
import com.rev.lms.content.repository.ProcessedCourseEventRepository;
import com.rev.lms.content.events.CourseEventProcessor;
import com.rev.lms.content.repository.CourseReferenceRepository;
import com.rev.lms.content.repository.LessonCompletionRepository;
import com.rev.lms.content.repository.LessonMongoRepository;
import com.rev.lms.content.repository.ModuleMongoRepository;
import com.rev.lms.content.service.ContentOrganizationService.CourseContext;
import com.rev.lms.content.service.CourseAccessService.ReaderAccess;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.bson.Document;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.SimpleMongoClientDatabaseFactory;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnabledIfEnvironmentVariable(named = "RUN_CONTENT_DATABASE_TESTS", matches = "true")
class LessonCompletionServiceIntegrationTest {
    private static final int TEACHER = 8;
    private static final int STUDENT = 12;
    private static final int OTHER_STUDENT = 24;
    private static final List<String> COLLECTIONS = List.of(
            "course_modules", "module_items", "lessons_mongo", "lesson_completion", "course_references");
    private static MongoClient client;
    private static MongoTemplate mongo;
    private static MongoTransactionManager transactionManager;
    private static ModuleMongoRepository modules;
    private static LessonMongoRepository lessons;
    private static LessonCompletionRepository completions;
    private static CourseReferenceRepository courses;
    private static ContentOutboxRepository outbox;
    private static String temporaryOutboxCollection;
    private static ContentOrganizationService organization;

    private CourseAccessService access;
    private LessonCompletionService service;
    private Authentication student;
    private Authentication otherStudent;
    private Authentication teacher;
    private CourseContext context;
    private CourseDetails details;
    private boolean safeToClean;

    @BeforeAll
    static void connect() {
        String password = System.getenv("MONGODB_CONTENT_SERVICE_PASSWORD");
        assertNotNull(password);
        assertFalse(password.isBlank());
        var builder = MongoClientSettings.builder()
                .applyToClusterSettings(cluster -> cluster.hosts(List.of(new ServerAddress("127.0.0.1", 27019))))
                .credential(MongoCredential.createCredential("content_service", "content_db", password.toCharArray()));
        var configuration = new MongoTransactionConfiguration();
        configuration.contentReplicaSetConnection().customize(builder);
        client = MongoClients.create(builder.build());
        var factory = new SimpleMongoClientDatabaseFactory(client, "content_db");
        mongo = new MongoTemplate(factory);
        transactionManager = configuration.mongoTransactionManager(factory);
        modules = new ModuleMongoRepository(mongo);
        lessons = new LessonMongoRepository(mongo);
        completions = new LessonCompletionRepository(mongo);
        courses = new CourseReferenceRepository(mongo);
        String collection = "content_outbox_test_" + UUID.randomUUID().toString().replace("-", "");
        assertFalse(mongo.collectionExists(collection));
        mongo.createCollection(collection);
        temporaryOutboxCollection = collection;
        outbox = new ContentOutboxRepository(mongo, collection);
        organization = new ContentOrganizationService(modules, lessons, completions, courses, transactionManager, org.mockito.Mockito.mock(com.rev.lms.content.repository.ContentOutboxRepository.class));
    }

    @BeforeEach
    void fixture() {
        safeToClean = false;
        int courseId = ThreadLocalRandom.current().nextInt(1_000_000_000, 2_000_000_000);
        context = new CourseContext(courseId, "PUBLISHED", TEACHER);
        for (String collection : COLLECTIONS) {
            assertFalse(mongo.exists(courseQuery(), Document.class, collection),
                    "Unexpected existing records for the temporary test course.");
        }
        assertFalse(mongo.exists(processedCourseQuery(), Document.class, "processed_events"));
        assertFalse(mongo.exists(Query.query(Criteria.where("payload.courseId").is(courseId())),
                Document.class, temporaryOutboxCollection));
        safeToClean = true;
        details = new CourseDetails(courseId, "Temporary test course", TEACHER, "PUBLISHED");
        access = mock(CourseAccessService.class);
        student = mock(Authentication.class);
        otherStudent = mock(Authentication.class);
        teacher = mock(Authentication.class);
        var first = new ReaderAccess(details, STUDENT, false);
        var second = new ReaderAccess(details, OTHER_STUDENT, false);
        when(access.requireReader(student, courseId)).thenReturn(first);
        when(access.requireProgress(student, courseId)).thenReturn(first);
        when(access.requireReader(otherStudent, courseId)).thenReturn(second);
        when(access.requireProgress(otherStudent, courseId)).thenReturn(second);
        when(access.requireReader(teacher, courseId)).thenReturn(new ReaderAccess(details, TEACHER, true));
        when(access.requireProgress(teacher, courseId)).thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN));
        service = new LessonCompletionService(access, modules, lessons, completions, courses, transactionManager, outbox);
    }

    @AfterEach
    void cleanup() {
        if (safeToClean) {
            for (String collection : COLLECTIONS) mongo.remove(courseQuery(), Document.class, collection);
            mongo.remove(processedCourseQuery(), Document.class, "processed_events");
            mongo.remove(Query.query(Criteria.where("payload.courseId").is(courseId())),
                    Document.class, temporaryOutboxCollection);
        }
    }

    @AfterAll
    static void disconnect() {
        try {
            if (temporaryOutboxCollection != null) mongo.dropCollection(temporaryOutboxCollection);
        } finally {
            if (client != null) client.close();
        }
    }

    @Test
    void oneOfTwoRequiredLessonsProducesPartialProgress() {
        String module = module();
        String first = lesson(module, "First", true);
        lesson(module, "Second", true);
        var response = service.recordProgress(student, courseId(), first, true);
        assertTrue(response.completed());
        assertEquals("COMPLETED", response.status());
        assertEquals(1, response.completedLessons());
        assertEquals(2, response.totalLessons());
        assertFalse(response.courseCompleted());
        assertEquals(List.of(first), service.courseProgress(student, courseId()).completedLessonIds());
    }

    @Test
    void allRequiredLessonsCompleteTheCourseAndUnmarkingReopensProgress() {
        String module = module();
        String first = lesson(module, "First", true);
        String second = lesson(module, "Second", true);
        service.recordProgress(student, courseId(), first, true);
        assertTrue(service.recordProgress(student, courseId(), second, true).courseCompleted());
        assertTrue(service.courseProgress(student, courseId()).courseCompleted());
        var undone = service.recordProgress(student, courseId(), first, false);
        assertFalse(undone.completed());
        assertEquals("NOT_STARTED", undone.status());
        assertEquals(1, undone.completedLessons());
        assertFalse(undone.courseCompleted());
        assertFalse(completions.isCompleted(courseId(), first, STUDENT));
    }

    @Test
    void duplicateCompletionDoesNotCreateRowsOrReplaceAuditTimestamp() {
        String id = lesson(module(), "Lesson", true);
        service.recordProgress(student, courseId(), id, true);
        Document original = record(id, STUDENT);
        assertNotNull(original);
        service.recordProgress(student, courseId(), id, true);
        Document unchanged = record(id, STUDENT);
        assertEquals(original, unchanged);
        assertEquals(1, mongo.count(courseQuery(), Document.class, "lesson_completion"));
        service.recordProgress(student, courseId(), id, false);
        service.recordProgress(student, courseId(), id, false);
        assertEquals(0, mongo.count(courseQuery(), Document.class, "lesson_completion"));
    }

    @Test
    void eachStudentOwnsSeparateCompletion() {
        String id = lesson(module(), "Lesson", true);
        assertTrue(service.set(student, courseId(), id, true));
        assertFalse(service.courseProgress(otherStudent, courseId()).courseCompleted());
        assertFalse(completions.isCompleted(courseId(), id, OTHER_STUDENT));
        assertFalse(service.set(otherStudent, courseId(), id, false));
        assertTrue(completions.isCompleted(courseId(), id, STUDENT));
    }

    @Test
    void draftAndAssessmentReferencesDoNotCountAsRequiredLessons() {
        String module = module();
        String published = lesson(module, "Published", true);
        String draft = lesson(module, "Draft", false);
        assertStatus(HttpStatus.NOT_FOUND, () -> service.recordProgress(student, courseId(), draft, true));
        String itemId = UUID.randomUUID().toString();
        mongo.insert(new Document("_id", itemId).append("item_id", itemId)
                .append("class_id", courseId()).append("module_id", module).append("kind", "ASSESSMENT")
                .append("lesson_id", null).append("assessment_id", courseId()).append("position", 2), "module_items");
        var response = service.recordProgress(student, courseId(), published, true);
        assertEquals(1, response.totalLessons());
        assertTrue(response.courseCompleted());
    }

    @Test
    void emptyOrDraftOnlyCourseIsNotAutomaticallyCompleted() {
        var module = module();
        assertEquals(0, service.courseProgress(student, courseId()).totalLessons());
        assertFalse(service.courseProgress(student, courseId()).courseCompleted());
        lesson(module, "Draft", false);
        assertFalse(service.courseProgress(student, courseId()).courseCompleted());
    }

    @Test
    void publishingNewRequiredLessonUpdatesDerivedCompletion() {
        String module = module();
        String first = lesson(module, "First", true);
        String draft = lesson(module, "Second", false);
        assertTrue(service.recordProgress(student, courseId(), first, true).courseCompleted());
        organization.saveLesson(context, draft, content("Second"), true, 1);
        var progress = service.courseProgress(student, courseId());
        assertEquals(2, progress.totalLessons());
        assertFalse(progress.courseCompleted());
    }

    @Test
    void deletedLessonCannotBeCompletedAndDoesNotCount() {
        String module = module();
        String id = lesson(module, "Removed", true);
        service.recordProgress(student, courseId(), id, true);
        organization.deleteLesson(context, id);
        assertStatus(HttpStatus.NOT_FOUND, () -> service.recordProgress(student, courseId(), id, true));
        assertFalse(completions.isCompleted(courseId(), id, STUDENT));
        assertEquals(0, service.courseProgress(student, courseId()).totalLessons());
        assertFalse(service.courseProgress(student, courseId()).courseCompleted());
    }

    @Test
    void legacyTeacherTaughtFlagDoesNotAlterLearnerProgress() {
        String id = lesson(module(), "Lesson", true);
        assertTrue(service.set(teacher, courseId(), id, true));
        assertTrue(completions.isCompleted(courseId(), id, TEACHER));
        assertFalse(completions.isCompleted(courseId(), id, STUDENT));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.recordProgress(teacher, courseId(), id, true));
        assertFalse(service.courseProgress(student, courseId()).courseCompleted());
    }

    @Test
    void unauthorizedOrInvalidRequestsDoNotWriteCompletion() {
        String id = lesson(module(), "Lesson", true);
        Authentication outsider = mock(Authentication.class);
        when(access.requireProgress(outsider, courseId())).thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.recordProgress(outsider, courseId(), id, true));
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.recordProgress(student, courseId(), id, null));
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.recordProgress(student, courseId(), "invalid-uuid", true));
        assertStatus(HttpStatus.NOT_FOUND, () -> service.recordProgress(student, courseId(), UUID.randomUUID().toString(), true));
        assertEquals(0, mongo.count(courseQuery(), Document.class, "lesson_completion"));
    }

    @Test
    void archivedCourseRejectsEvenLegacyTeacherWrites() {
        String id = lesson(module(), "Lesson", true);
        when(access.requireReader(teacher, courseId())).thenReturn(
                new ReaderAccess(new CourseDetails(courseId(), "Archived", TEACHER, "ARCHIVED"), TEACHER, true));
        assertStatus(HttpStatus.CONFLICT, () -> service.set(teacher, courseId(), id, true));
        assertEquals(0, mongo.count(courseQuery(), Document.class, "lesson_completion"));
    }

    @Test
    void transactionalFailureRollsBackCompletionAndCourseLock() {
        String id = lesson(module(), "Lesson", true);
        long initialRevision = revision();
        LessonCompletionRepository failing = spy(completions);
        doAnswer(invocation -> {
            invocation.callRealMethod();
            throw new IllegalStateException("Simulated failure after writing completion");
        }).when(failing).set(courseId(), id, STUDENT, true);
        var failingService = new LessonCompletionService(access, modules, lessons, failing, courses, transactionManager, outbox);
        assertThrows(IllegalStateException.class, () -> failingService.recordProgress(student, courseId(), id, true));
        assertFalse(completions.isCompleted(courseId(), id, STUDENT));
        assertEquals(initialRevision, revision());
    }

    @Test
    void versionedContentLocationLookupUsesActualMongoReferences() {
        String module = module();
        String id = lesson(module, "Lesson", true);
        var locations = new ContentLocationRepository(mongo);
        assertEquals(courseId(), locations.courseForModule(module).orElseThrow());
        assertEquals(courseId(), locations.courseForLesson(id).orElseThrow());
        organization.deleteLesson(context, id);
        assertTrue(locations.courseForLesson(id).isEmpty());
    }

    @Test
    void emitsOnlyLearnerCompletionTransitionsAndFinalCourseCompletion() {
        String module = module();
        String first = lesson(module, "First", true);
        String second = lesson(module, "Second", true);
        service.recordProgress(student, courseId(), first, true);
        service.recordProgress(student, courseId(), first, true);
        assertEquals(1, outbox.pending(50).size());
        service.recordProgress(student, courseId(), second, true);
        var events = outbox.pending(50);
        assertEquals(3, events.size());
        assertEquals(List.of("LessonCompleted", "LessonCompleted", "CourseCompleted"),
                events.stream().map(event -> Document.parse(event.envelope()).getString("eventType")).toList());
        assertTrue(events.stream().allMatch(event -> event.learnerKey().equals(Integer.toString(STUDENT))));
        assertEquals(3, events.stream().map(ContentOutboxRepository.PendingEvent::eventId).distinct().count());
        Document envelope = Document.parse(events.getLast().envelope());
        assertEquals(1, envelope.getInteger("schemaVersion"));
        assertNotNull(envelope.getString("occurredAt"));
        assertNotNull(envelope.getString("traceId"));
        Document payload = envelope.get("payload", Document.class);
        assertEquals(courseId(), payload.getInteger("courseId"));
        assertEquals(STUDENT, payload.getInteger("learnerId"));
        assertEquals(2, payload.getInteger("completedLessons"));
        service.recordProgress(student, courseId(), second, false);
        assertEquals(5, outbox.pending(50).size());
        assertEquals(List.of("LessonCompleted","LessonCompleted","CourseCompleted","LessonCompletionRevoked","CourseCompletionRevoked"),
            outbox.pending(50).stream().map(event -> Document.parse(event.envelope()).getString("eventType")).toList());
    }

    @Test
    void legacyTeachingFlagsNeverQueueLearnerEvents() {
        String id = lesson(module(), "Lesson", true);
        assertTrue(service.set(teacher, courseId(), id, true));
        assertTrue(outbox.pending(50).isEmpty());
        // The legacy student endpoint, however, is still real learner progress.
        assertTrue(service.set(student, courseId(), id, true));
        assertEquals(2, outbox.pending(50).size());
    }

    @Test
    void failureAfterOutboxInsertRollsBackCompletionAndBothEvents() {
        String id = lesson(module(), "Lesson", true);
        long initialRevision = revision();
        ContentOutboxRepository failingOutbox = spy(outbox);
        doAnswer(invocation -> {
            invocation.callRealMethod();
            throw new IllegalStateException("Deliberate outbox failure");
        }).when(failingOutbox).recordCompletion(courseId(), STUDENT, id, 1, 1, true);
        var failingService = new LessonCompletionService(access, modules, lessons, completions,
                courses, transactionManager, failingOutbox);
        assertThrows(IllegalStateException.class, () -> failingService.recordProgress(student, courseId(), id, true));
        assertFalse(completions.isCompleted(courseId(), id, STUDENT));
        assertTrue(outbox.pending(50).isEmpty());
        assertEquals(initialRevision, revision());
    }

    @Test
    void actualOutboxCollectionAcceptsEventSchemaWithoutCommittingSyntheticEvents() {
        var productionOutbox = new ContentOutboxRepository(mongo, "outbox_events");
        Query query = Query.query(Criteria.where("payload.courseId").is(courseId()));
        assertEquals(0, mongo.count(query, Document.class, "outbox_events"));
        new org.springframework.transaction.support.TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            productionOutbox.recordCompletion(courseId(), STUDENT, UUID.randomUUID().toString(), 1, 1, true);
            assertEquals(2, mongo.count(query, Document.class, "outbox_events"));
            status.setRollbackOnly();
        });
        assertEquals(0, mongo.count(query, Document.class, "outbox_events"));
    }

    @Test
    void acknowledgedOutboxEventsAreNotPendingAgain() {
        String id = lesson(module(), "Lesson", true);
        service.recordProgress(student, courseId(), id, true);
        var pending = outbox.pending(50);
        assertEquals(2, pending.size());
        var publisher = mock(com.rev.lms.content.events.ContentEventPublisher.class);
        new com.rev.lms.content.events.ContentOutboxRelay(outbox, publisher).publishPending();
        assertTrue(outbox.pending(50).isEmpty());
        for (var event : pending) {
            Document stored = mongo.findById(event.eventId(), Document.class, temporaryOutboxCollection);
            assertNotNull(stored);
            assertEquals("SENT", stored.getString("status"));
            assertNotNull(stored.getDate("sent_at"));
            verify(publisher).publish(event);
        }
    }

    @Test
    void courseEventsDeduplicateAndDoNotLetStalePublicationReverseArchive() {
        String id = lesson(module(), "Lesson", true);
        var processed = new ProcessedCourseEventRepository(mongo);
        var processor = new CourseEventProcessor(courses, processed, transactionManager);
        String key = Integer.toString(courseId());
        var time = java.time.Instant.parse("2026-01-01T12:00:00Z");
        String publishedId = UUID.randomUUID().toString();
        String published = courseEvent(publishedId, "CoursePublished", time, courseId());
        processor.process(key, published);
        long revision = revision();
        processor.process(key, published);
        assertEquals(revision, revision());
        String archiveId = UUID.randomUUID().toString();
        processor.process(key, courseEvent(archiveId, "CourseArchived", time.plusSeconds(10), courseId()));
        processor.process(key, courseEvent(UUID.randomUUID().toString(), "CoursePublished", time.plusSeconds(1), courseId()));
        Document stored = mongo.findOne(courseQuery(), Document.class, "course_references");
        assertEquals("ARCHIVED", stored.getString("course_status"));
        assertEquals(archiveId, stored.getString("last_course_event_id"));
        assertEquals(3, mongo.count(processedCourseQuery(), Document.class, "processed_events"));
        assertStatus(HttpStatus.CONFLICT, () -> service.recordProgress(student, courseId(), id, true));
        assertStatus(HttpStatus.CONFLICT, () -> organization.createModule(context, "Blocked"));
    }

    @Test
    void invalidCourseEventDoesNotChangeProjectionOrProcessedIds() {
        var processor = new CourseEventProcessor(courses, new ProcessedCourseEventRepository(mongo), transactionManager);
        String event = courseEvent(UUID.randomUUID().toString(), "CoursePublished", java.time.Instant.now(), courseId());
        assertThrows(IllegalArgumentException.class, () -> processor.process("999", event));
        assertFalse(mongo.exists(courseQuery(), Document.class, "course_references"));
        assertEquals(0, mongo.count(processedCourseQuery(), Document.class, "processed_events"));
    }

    @Test
    void failedConsumerTransactionRollsBackProjectionAndProcessedEventId() {
        module();
        long initialRevision = revision();
        String eventId = UUID.randomUUID().toString();
        var failing = spy(new ProcessedCourseEventRepository(mongo));
        doAnswer(invocation -> {
            invocation.callRealMethod();
            throw new IllegalStateException("Deliberate consumer failure");
        }).when(failing).record(eventId, courseId());
        var processor = new CourseEventProcessor(courses, failing, transactionManager);
        String message = courseEvent(eventId, "CourseArchived", java.time.Instant.now(), courseId());
        assertThrows(IllegalStateException.class, () -> processor.process(Integer.toString(courseId()), message));
        Document stored = mongo.findOne(courseQuery(), Document.class, "course_references");
        assertEquals("PUBLISHED", stored.getString("course_status"));
        assertEquals(initialRevision, revision());
        assertEquals(0, mongo.count(processedCourseQuery(), Document.class, "processed_events"));
    }

    private Query processedCourseQuery() {
        return Query.query(Criteria.where("course_id").is(courseId()).and("consumer_name").is("content-service"));
    }

    private static String courseEvent(String id, String type, java.time.Instant time, int courseId) {
        return new Document("eventId", id).append("eventType", type).append("occurredAt", time.toString())
                .append("schemaVersion", 1).append("traceId", "test-trace")
                .append("payload", new Document("courseId", courseId)).toJson();
    }

    private String module() { return organization.createModule(context, "Module").id(); }

    private String lesson(String module, String name, boolean publish) {
        return organization.createLesson(context, module, content(name), publish).id();
    }

    private static Map<String,Object> content(String name) {
        return Map.of("name", name, "learningObjectives", List.of("Explain the topic"),
                "description", Map.of("type", "doc", "content", List.of(
                        Map.of("type", "paragraph", "content", List.of(
                                Map.of("type", "text", "text", "Example lesson explanation."))))));
    }

    private int courseId() { return context.courseId(); }

    private Query courseQuery() { return Query.query(Criteria.where("class_id").is(courseId())); }

    private Document record(String lessonId, int userId) {
        return mongo.findOne(Query.query(Criteria.where("class_id").is(courseId())
                .and("lesson_id").is(lessonId).and("user_id").is(userId)), Document.class, "lesson_completion");
    }

    private long revision() {
        return mongo.findOne(courseQuery(), Document.class, "course_references")
                .get("organization_revision", Number.class).longValue();
    }

    private static void assertStatus(HttpStatus expected, Runnable work) {
        assertEquals(expected, assertThrows(ResponseStatusException.class, work::run).getStatusCode());
    }
}
