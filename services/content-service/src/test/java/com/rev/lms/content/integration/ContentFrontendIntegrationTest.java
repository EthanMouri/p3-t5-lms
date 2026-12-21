package com.rev.lms.content.integration;

import com.mongodb.MongoClientSettings;
import com.mongodb.MongoCredential;
import com.mongodb.ServerAddress;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.rev.lms.content.ContentServiceApplication;
import com.rev.lms.content.configuration.MongoTransactionConfiguration;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.NewTopic;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.SimpleMongoClientDatabaseFactory;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real HTTP and real Spring Security, using temporary signed JWTs and test-only HTTP stubs
 * for teammate services. Does not contact or change the real identity/course/enrollment services.
 */
@EnabledIfEnvironmentVariable(named = "RUN_CONTENT_FRONTEND_TESTS", matches = "true")
class ContentFrontendIntegrationTest {
    private static final String BROKER = "127.0.0.1:9092";
    private static final int TEACHER = 8;
    private static final int STUDENT = 12;
    private static final int OUTSIDER = 24;
    private static final List<String> COURSE_COLLECTIONS = List.of(
            "course_modules", "module_items", "lessons_mongo", "lesson_completion", "course_references");

    @Test
    void originalFrontendApiWorksWithRealContentService() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        int courseId = ThreadLocalRandom.current().nextInt(1_000_000_000, 2_000_000_000);
        String assessmentModuleId = UUID.randomUUID().toString();
        String outboxCollection = "content_frontend_test_" + suffix;
        String courseTopic = "lms.content.frontend-test-" + suffix + "-course";
        String contentTopic = "lms.content.frontend-test-" + suffix + "-content";
        String group = "content-frontend-test-" + suffix;
        String assessmentTopic="lms.content.frontend-test-"+suffix+"-assessment";
        List<String> topics = List.of(courseTopic, courseTopic + ".DLT", contentTopic, assessmentTopic, assessmentTopic+".DLT");
        MongoClientSettings.Builder builder = MongoClientSettings.builder()
                .applyToClusterSettings(cluster -> cluster.hosts(List.of(new ServerAddress("127.0.0.1", 27019))))
                .credential(MongoCredential.createCredential("content_service", "content_db",
                        requirePassword().toCharArray()));
        new MongoTransactionConfiguration().contentReplicaSetConnection().customize(builder);

        // All writes use this one synthetic course and a unique outbox collection, never a real course.
        try (MongoClient mongoClient = MongoClients.create(builder.build());
             Admin admin = Admin.create(Map.of("bootstrap.servers", BROKER))) {
            MongoTemplate mongo = new MongoTemplate(new SimpleMongoClientDatabaseFactory(mongoClient, "content_db"));
            Query testCourse = Query.query(Criteria.where("class_id").is(courseId));
            for (String collection : COURSE_COLLECTIONS) {
                assertFalse(mongo.exists(testCourse, Document.class, collection),
                        "Temporary test course ID already exists; refusing to modify it.");
            }
            assertFalse(mongo.collectionExists(outboxCollection));
            assertFalse(mongo.exists(Query.query(Criteria.where("assessment_id").is(courseId)),
                    Document.class, "module_items"));
            boolean outboxCreated = false;
            boolean topicsRequested = false;
            HttpServer stubs = null;
            try {
                mongo.createCollection(outboxCollection);
                outboxCreated = true;
                seedAssessmentReference(mongo, courseId, assessmentModuleId);
                topicsRequested = true;
                admin.createTopics(topics.stream().map(topic -> new NewTopic(topic, 1, (short) 1)).toList())
                        .all().get(25, TimeUnit.SECONDS);

                KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
                generator.initialize(2048);
                KeyPair keys = generator.generateKeyPair();
                stubs = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
                stubs.start();
                String issuer = "http://127.0.0.1:" + stubs.getAddress().getPort();
                String teacherToken = token(keys, issuer, TEACHER, "TEACHER");
                String studentToken = token(keys, issuer, STUDENT, "STUDENT");
                String outsiderToken = token(keys, issuer, OUTSIDER, "STUDENT");
                registerStubs(stubs, keys, courseId, assessmentModuleId, teacherToken, studentToken, outsiderToken);

                // A different config name bypasses the real configuration server for this isolated app.
                // The actual shared security chain, Mongo repositories, controllers and Kafka beans still run.
                try (ConfigurableApplicationContext context = new SpringApplicationBuilder(ContentServiceApplication.class)
                        .run("--spring.config.name=content-frontend-integration-test",
                                "--spring.cloud.config.enabled=false",
                                "--spring.cloud.config.import-check.enabled=false",
                                "--spring.application.name=content-service",
                                "--spring.main.banner-mode=off",
                                "--server.address=127.0.0.1", "--server.port=0",
                                "--spring.mongodb.host=127.0.0.1", "--spring.mongodb.port=27019",
                                "--spring.mongodb.database=content_db", "--spring.mongodb.authentication-database=content_db",
                                "--spring.mongodb.username=content_service",
                                "--spring.mongodb.password=${MONGODB_CONTENT_SERVICE_PASSWORD}",
                                "--spring.data.mongodb.auto-index-creation=false",
                                "--spring.security.oauth2.resourceserver.jwt.issuer-uri=" + issuer,
                                "--spring.security.oauth2.resourceserver.jwt.jwk-set-uri=" + issuer + "/.well-known/jwks.json",
                                "--spring.security.oauth2.resourceserver.jwt.audiences[0]=lms-api",
                                "--spring.kafka.bootstrap-servers=" + BROKER,
                                "--spring.kafka.consumer.group-id=" + group,
                                "--spring.kafka.consumer.auto-offset-reset=earliest",
                                "--spring.kafka.consumer.enable-auto-commit=false",
                                "--spring.kafka.consumer.key-deserializer=org.apache.kafka.common.serialization.StringDeserializer",
                                "--spring.kafka.consumer.value-deserializer=org.apache.kafka.common.serialization.StringDeserializer",
                                "--spring.kafka.producer.key-serializer=org.apache.kafka.common.serialization.StringSerializer",
                                "--spring.kafka.producer.value-serializer=org.apache.kafka.common.serialization.StringSerializer",
                                "--lms.content.kafka.course-topic=" + courseTopic,
                                "--lms.content.kafka.assessment-topic="+assessmentTopic,
                                "--lms.content.kafka.content-topic=" + contentTopic,
                                "--lms.content.outbox.collection=" + outboxCollection,
                                "--lms.content.course-service-url=" + issuer,
                                "--lms.content.enrollment-service-url=" + issuer,
                                "--logging.level.org.apache.kafka=WARN")) {
                    int port = context.getEnvironment().getRequiredProperty("local.server.port", Integer.class);
                    verifyOpenApi(port, teacherToken);
                    runFrontend("http://127.0.0.1:" + port + "/api", courseId, teacherToken, studentToken, outsiderToken);
                }
            } finally {
                try {
                    if (stubs != null) stubs.stop(0);
                    for (String collection : COURSE_COLLECTIONS) mongo.remove(testCourse, Document.class, collection);
                    if (outboxCreated) mongo.dropCollection(outboxCollection);
                } finally {
                    if (topicsRequested) {
                        try {
                            admin.deleteTopics(topics).all().get(25, TimeUnit.SECONDS);
                        } finally {
                            try {
                                admin.deleteConsumerGroups(List.of(group)).all().get(10, TimeUnit.SECONDS);
                            } catch (Exception ignored) { /* Group may not have been created during a failed startup. */ }
                        }
                    }
                }
            }
        }
    }

    private static void verifyOpenApi(int port, String token) throws Exception {
        URI endpoint = URI.create("http://127.0.0.1:" + port + "/v3/api-docs");
        try (HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build()) {
            var anonymous = http.send(HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(10)).GET().build(),
                    HttpResponse.BodyHandlers.discarding());
            assertEquals(401, anonymous.statusCode(), "API documentation must honor shared authentication.");
            var authorized = http.send(HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + token).GET().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, authorized.statusCode(), "Authenticated Content Service OpenAPI document is unavailable.");
            Document paths = Document.parse(authorized.body()).get("paths", Document.class);
            assertNotNull(paths);
            for (String path : List.of(
                    "/api/v1/courses/{courseId}/modules", "/api/v1/modules/{moduleId}/lessons",
                    "/api/v1/modules/{moduleId}/order", "/api/v1/courses/{courseId}/content",
                    "/api/v1/lessons/{lessonId}/progress",
                    "/api/v1/courses/{courseId}/content/progress",
                    "/api/v1/module3/courses/{courseId}/lessons/{lessonId}/editor")) {
                assertTrue(paths.containsKey(path), "Missing OpenAPI path: " + path);
            }
        }
    }

    private static String requirePassword() {
        String password = System.getenv("MONGODB_CONTENT_SERVICE_PASSWORD");
        assertNotNull(password);
        assertFalse(password.isBlank());
        return password;
    }

    private static void seedAssessmentReference(MongoTemplate mongo, int courseId, String moduleId) {
        String itemId = UUID.randomUUID().toString();
        mongo.insert(new Document("_id", moduleId).append("module_id", moduleId)
                .append("class_id", courseId).append("name", "Assessment module")
                .append("position", 0).append("created_by", TEACHER).append("created_at", new Date()), "course_modules");
        mongo.insert(new Document("_id", itemId).append("item_id", itemId)
                .append("class_id", courseId).append("module_id", moduleId).append("kind", "ASSESSMENT")
                .append("lesson_id", null).append("assessment_id", courseId).append("position", 0), "module_items");
    }

    private static void registerStubs(HttpServer server, KeyPair keys, int courseId, String moduleId,
                                      String teacherToken, String studentToken, String outsiderToken) {
        RSAPublicKey publicKey = (RSAPublicKey) keys.getPublic();
        Document key = new Document("kty", "RSA").append("alg", "RS256").append("use", "sig")
                .append("kid", "content-frontend-test")
                .append("n", base64(unsigned(publicKey.getModulus().toByteArray())))
                .append("e", base64(unsigned(publicKey.getPublicExponent().toByteArray())));
        server.createContext("/.well-known/jwks.json", exchange ->
                write(exchange, 200, new Document("keys", List.of(key))));

        String basePath = "/api/v1/courses/" + courseId;
        List<String> allowed = List.of("Bearer " + teacherToken, "Bearer " + studentToken, "Bearer " + outsiderToken);
        server.createContext(basePath, exchange -> {
            String authorization = exchange.getRequestHeaders().getFirst("Authorization");
            if (authorization == null || !allowed.contains(authorization)) {
                write(exchange, 401, new Document()); return;
            }
            write(exchange, 200, new Document("classId", courseId)
                    .append("className", "Temporary content integration course")
                    .append("teacherId", TEACHER).append("courseStatus", "PUBLISHED"));
        });
        server.createContext(basePath + "/enrollments/me", exchange -> {
            if (("Bearer " + studentToken).equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                write(exchange, 200, new Document("classId", courseId)
                        .append("studentId", STUDENT).append("enrollmentStatus", "CONFIRMED"));
            } else {
                write(exchange, 404, new Document());
            }
        });
        server.createContext("/api/v1/assessments/courses/"+courseId+"/modules/", exchange -> {
            exchange.sendResponseHeaders(204,-1);exchange.close();
        });
        server.createContext(basePath + "/assessments", exchange -> {
            String authorization = exchange.getRequestHeaders().getFirst("Authorization");
            if (!("Bearer " + teacherToken).equals(authorization) && !("Bearer " + studentToken).equals(authorization)) {
                write(exchange, 403, new Document()); return;
            }
            Document summary = new Document("id", courseId).append("courseId", courseId)
                    .append("moduleId", moduleId).append("title", "Temporary assessment").append("description", "Test metadata")
                    .append("startAt", "2026-01-01T12:00:00Z").append("dueAt", "2026-01-01T13:00:00Z")
                    .append("timeLimitMinutes", 20).append("maxAttempts", 2).append("questionCount", 5)
                    .append("attemptsRemaining", 2).append("latestScore", null).append("activeAttemptId", null)
                    .append("completed", false).append("archived", false).append("version", 1)
                    .append("publicationStatus", "Published");
            write(exchange, 200, new Document(Integer.toString(courseId), summary));
        });
    }

    private static void write(HttpExchange exchange, int status, Document document) throws IOException {
        byte[] data = document.toJson().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, data.length);
        try (var body = exchange.getResponseBody()) {
            body.write(data);
        }
    }

    private static String token(KeyPair keys, String issuer, int id, String role) throws Exception {
        long now = Instant.now().getEpochSecond();
        String header = new Document("alg", "RS256").append("typ", "JWT").append("kid", "content-frontend-test").toJson();
        String claims = new Document("iss", issuer).append("aud", List.of("lms-api"))
                .append("sub", Integer.toString(id)).append("email", "test-" + id + "@example.invalid")
                .append("roles", List.of(role)).append("status", "ACTIVE")
                .append("iat", now).append("exp", now + 600).append("jti", UUID.randomUUID().toString()).toJson();
        String body = base64(header.getBytes(StandardCharsets.UTF_8)) + "." + base64(claims.getBytes(StandardCharsets.UTF_8));
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(keys.getPrivate());
        signature.update(body.getBytes(StandardCharsets.UTF_8));
        return body + "." + base64(signature.sign());
    }

    private static byte[] unsigned(byte[] value) {
        return value.length > 1 && value[0] == 0 ? Arrays.copyOfRange(value, 1, value.length) : value;
    }

    private static String base64(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private static void runFrontend(String baseUrl, int courseId, String teacher, String student, String outsider)
            throws Exception {
        Path root = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        while (root != null && !Files.isRegularFile(root.resolve("frontend/package.json"))) root = root.getParent();
        assertNotNull(root, "Repository root not found.");
        boolean windows = System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT).contains("windows");
        List<String> command = windows
                ? List.of("cmd.exe", "/d", "/c", "npm", "run", "test", "--", "src/api/contentServiceHttp.test.ts")
                : List.of("npm", "run", "test", "--", "src/api/contentServiceHttp.test.ts");
        ProcessBuilder processBuilder = new ProcessBuilder(command).directory(root.resolve("frontend").toFile());
        processBuilder.environment().remove("MONGODB_CONTENT_SERVICE_PASSWORD");
        processBuilder.environment().put("CONTENT_TEST_BASE_URL", baseUrl);
        // Axios now creates a separate refresh client at import time. Both clients must
        // target this isolated HTTP server in Node, not the browser-relative /api URL.
        processBuilder.environment().put("VITE_API_URL", baseUrl);
        processBuilder.environment().put("NO_PROXY", "127.0.0.1,localhost");
        processBuilder.environment().put("no_proxy", "127.0.0.1,localhost");
        processBuilder.environment().put("CONTENT_TEST_COURSE_ID", Integer.toString(courseId));
        processBuilder.environment().put("CONTENT_TEST_TEACHER_TOKEN", teacher);
        processBuilder.environment().put("CONTENT_TEST_STUDENT_TOKEN", student);
        processBuilder.environment().put("CONTENT_TEST_OUTSIDER_TOKEN", outsider);
        // No test credentials are written into frontend source, .env files, or the process arguments.
        Path output = Files.createTempFile("content-frontend-test-", ".log");
        Process process = null;
        try {
            process = processBuilder.redirectErrorStream(true).redirectOutput(output.toFile()).start();
            assertTrue(process.waitFor(120, TimeUnit.SECONDS), "Timed out running the frontend integration test.");
            String result = Files.readString(output)
                    .replace(teacher, "[temporary token]").replace(student, "[temporary token]").replace(outsider, "[temporary token]");
            System.out.println(result);
            assertEquals(0, process.exitValue(), "Frontend HTTP integration test failed. See the frontend test output above.");
        } finally {
            if (process != null && process.isAlive()) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
            }
            Files.deleteIfExists(output);
        }
    }
}
