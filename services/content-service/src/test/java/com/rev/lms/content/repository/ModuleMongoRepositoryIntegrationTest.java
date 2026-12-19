package com.rev.lms.content.repository;

import com.mongodb.MongoClientSettings;
import com.mongodb.MongoCredential;
import com.mongodb.ServerAddress;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RUN_CONTENT_DATABASE_TESTS", matches = "true")
class ModuleMongoRepositoryIntegrationTest {

    private static MongoClient client;
    private static ModuleMongoRepository repository;

    private static final int COURSE_ID = 1;

    private static final String MODULE_ID = "f13f140f-5222-5cd3-b60b-c3e9a0c32b5c";

    private static final String LESSON_ID = "241b70ee-5392-571b-bd46-45d3241f2f36";

    @BeforeAll
    static void setup() {
        String password = System.getenv(
                "MONGODB_CONTENT_SERVICE_PASSWORD");

        assertNotNull(password);
        assertFalse(password.isBlank());

        MongoCredential credential = MongoCredential.createCredential(
                "content_service",
                "content_db",
                password.toCharArray());

        MongoClientSettings settings = MongoClientSettings.builder()
                .applyToClusterSettings(builder -> builder.mode(com.mongodb.connection.ClusterConnectionMode.SINGLE)
                                .requiredReplicaSetName("content-replica-set").hosts(
                        List.of(new ServerAddress(
                                "127.0.0.1", 27019))))
                .credential(credential)
                .build();

        client = MongoClients.create(settings);

        MongoTemplate mongo = new MongoTemplate(
                client, "content_db");

        repository = new ModuleMongoRepository(mongo);
    }

    @AfterAll
    static void cleanup() {
        if (client != null) {
            client.close();
        }
    }

    @Test
    void modulesAreRetrievedInOrder() {
        var modules = repository.findModules(COURSE_ID);

        assertEquals(12, modules.size());

        assertEquals(
                "Relational Foundations",
                modules.getFirst().name());

        for (int index = 0; index < modules.size(); index++) {
            assertEquals(index, modules.get(index).position());
        }
    }

    @Test
    void moduleItemsContainLessonsAndAssessments() {
        var items = repository.findItems(COURSE_ID);

        assertEquals(84, items.size());

        assertEquals(60, items.stream()
                .filter(item -> "lesson".equals(item.kind()))
                .count());

        assertEquals(24, items.stream()
                .filter(item -> "assessment".equals(item.kind()))
                .count());
    }

    @Test
    void moduleCanBeRetrievedById() {
        var module = repository.findModule(
                COURSE_ID, MODULE_ID).orElseThrow();

        assertEquals("Relational Foundations", module.name());
    }

    @Test
    void lessonCanBeResolvedToItsModule() {
        assertEquals(
                MODULE_ID,
                repository.findLessonModule(
                        COURSE_ID, LESSON_ID).orElseThrow());

        assertEquals(
                "Relational Foundations",
                repository.findLessonModuleSummary(
                        COURSE_ID, LESSON_ID).orElseThrow().name());
    }

    @Test
    void contentCannotBeRetrievedThroughTheWrongCourse() {
        assertTrue(repository.findModule(2, MODULE_ID).isEmpty());
        assertTrue(repository.findLessonModule(2, LESSON_ID).isEmpty());
    }
}