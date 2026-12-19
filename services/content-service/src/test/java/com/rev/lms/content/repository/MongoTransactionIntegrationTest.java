package com.rev.lms.content.repository;

import com.mongodb.MongoClientSettings;
import com.mongodb.MongoCredential;
import com.mongodb.ServerAddress;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.rev.lms.content.configuration.MongoTransactionConfiguration;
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
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RUN_CONTENT_DATABASE_TESTS", matches = "true")
class MongoTransactionIntegrationTest {

    private static final int TEST_COURSE_ID = Integer.MAX_VALUE;
    private static final int AUTHOR_ID = 12;

    private static MongoClient client;
    private static MongoTemplate mongo;
    private static TransactionTemplate transactions;
    private static LessonMongoRepository lessons;
    private String lessonId;
    private String itemId;
    private String moduleId;

    @BeforeAll
    static void connect() {
        String password = System.getenv("MONGODB_CONTENT_SERVICE_PASSWORD");
        assertNotNull(password);
        assertFalse(password.isBlank());

        MongoClientSettings.Builder builder = MongoClientSettings.builder()
                .applyToClusterSettings(cluster ->
                        cluster.hosts(List.of(new ServerAddress("127.0.0.1", 27019))))
                .credential(MongoCredential.createCredential(
                        "content_service", "content_db", password.toCharArray()));
        MongoTransactionConfiguration configuration = new MongoTransactionConfiguration();
        configuration.contentReplicaSetConnection().customize(builder);

        client = MongoClients.create(builder.build());
        var databaseFactory = new SimpleMongoClientDatabaseFactory(client, "content_db");
        mongo = new MongoTemplate(databaseFactory);
        transactions = new TransactionTemplate(configuration.mongoTransactionManager(databaseFactory));
        lessons = new LessonMongoRepository(mongo);
    }

    @BeforeEach
    void identifiers() {
        lessonId = UUID.randomUUID().toString();
        itemId = UUID.randomUUID().toString();
        moduleId = UUID.randomUUID().toString();
    }

    @AfterEach
    void removeOnlyTestRecords() {
        if (mongo != null && lessonId != null) {
            mongo.remove(byId(itemId), Document.class, "module_items");
            mongo.remove(byId(lessonId), Document.class, "lessons_mongo");
        }
    }

    @AfterAll
    static void disconnect() {
        if (client != null) client.close();
    }

    @Test
    void writesInTwoCollectionsAreCommittedTogether() {
        transactions.executeWithoutResult(status -> insertLessonAndItem());
        assertTrue(exists(lessonId, "lessons_mongo"));
        assertTrue(exists(itemId, "module_items"));
    }

    @Test
    void exceptionRollsBackBothWrites() {
        assertThrows(IllegalStateException.class, () ->
                transactions.executeWithoutResult(status -> {
                    insertLessonAndItem();
                    assertTrue(exists(lessonId, "lessons_mongo"));
                    assertTrue(exists(itemId, "module_items"));
                    throw new IllegalStateException("Simulated failure after both writes");
                }));
        assertFalse(exists(lessonId, "lessons_mongo"));
        assertFalse(exists(itemId, "module_items"));
    }

    private void insertLessonAndItem() {
        lessons.insertLesson(TEST_COURSE_ID, moduleId, lessonId,
                Map.of("name", "Temporary transaction test"), false, AUTHOR_ID);

        mongo.insert(new Document("_id", itemId)
                .append("item_id", itemId)
                .append("class_id", TEST_COURSE_ID)
                .append("module_id", moduleId)
                .append("kind", "LESSON")
                .append("lesson_id", lessonId)
                .append("assessment_id", null)
                .append("position", 0), "module_items");
    }

    private boolean exists(String id, String collection) {
        return mongo.exists(byId(id), Document.class, collection);
    }

    private Query byId(String id) {
        return Query.query(Criteria.where("_id").is(id));
    }
}
