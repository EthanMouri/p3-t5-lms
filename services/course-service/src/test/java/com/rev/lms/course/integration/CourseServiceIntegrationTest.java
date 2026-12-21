package com.rev.lms.course.integration;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.rev.lms.course.CourseServiceApplication;
import com.rev.lms.course.dto.CourseRequest;
import com.rev.lms.course.security.CourseActor;
import com.rev.lms.course.service.CourseService;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;

/** Real HTTP, JWT validation, isolated MySQL, Kafka listener, outbox, and DLT. */
@EnabledIfEnvironmentVariable(named = "RUN_COURSE_DATABASE_TESTS", matches = "true")
class CourseServiceIntegrationTest {
    private static final String BROKER = "127.0.0.1:9092";
    private static final String ISSUER = "http://127.0.0.1:8081";
    private static final String PREFIX = "lms.course.test-" + UUID.randomUUID();
    private static final String COMMANDS = PREFIX + "-commands";
    private static final String EVENTS = PREFIX + "-events";
    private static final String REPLIES = PREFIX + "-replies";
    private static final List<String> TOPICS = List.of(COMMANDS, COMMANDS + ".DLT", EVENTS, REPLIES);
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private static Admin admin;
    private static HttpServer identity;
    private static ConfigurableApplicationContext application;
    private static RSAKey keys;
    private static ObjectMapper json;
    private static JdbcTemplate jdbc;
    private static String url, teacher, other, student, administrator;
    private static final LocalDate START = LocalDate.now().plusDays(1);
    private static final LocalDate END = START.plusDays(20);

    @BeforeAll
    static void start() throws Exception {
        String database = System.getenv("COURSE_TEST_DATABASE_URL");
        assertNotNull(database, "Use the installer to provision the disposable MySQL instance.");
        assertNotNull(System.getenv("COURSE_TEST_DATABASE_PASSWORD"));
        admin = Admin.create(Map.of("bootstrap.servers", BROKER));
        admin.createTopics(TOPICS.stream().map(topic -> new NewTopic(topic, 1, (short)1)).toList())
                .all().get(30, TimeUnit.SECONDS);
        keys = new RSAKeyGenerator(2048).keyID("course-test").generate();
        identity = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        identity.createContext("/.well-known/jwks.json", exchange -> {
            byte[] body = new JWKSet(keys.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var stream = exchange.getResponseBody()) { stream.write(body); }
        });
        identity.createContext("/api/auth/me", exchange -> {
            byte[] body = "{\"userId\":8,\"email\":\"teacher@example.invalid\",\"firstName\":\"Alex\",\"lastName\":\"Teacher\",\"role\":\"TEACHER\"}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var stream = exchange.getResponseBody()) { stream.write(body); }
        });
        identity.start();
        String identityUrl = "http://127.0.0.1:" + identity.getAddress().getPort();
        teacher = token(8, "TEACHER", "lms-api");
        other = token(9, "TEACHER", "lms-api");
        student = token(12, "STUDENT", "lms-api");
        administrator = token(1, "ADMIN", "lms-api");

        application = new SpringApplicationBuilder(CourseServiceApplication.class).run(
                "--spring.config.name=course-integration-test",
                "--spring.cloud.config.enabled=false",
                "--spring.cloud.config.import-check.enabled=false",
                "--spring.application.name=course-service",
                "--spring.main.banner-mode=off",
                "--server.address=127.0.0.1", "--server.port=0",
                "--spring.datasource.url=" + database, "--spring.datasource.username=course_service",
                "--spring.datasource.password=${COURSE_TEST_DATABASE_PASSWORD}", "--spring.sql.init.mode=never",
                "--spring.flyway.baseline-on-migrate=true", "--spring.flyway.baseline-version=0",
                "--spring.flyway.clean-disabled=true",
                "--spring.security.oauth2.resourceserver.jwt.issuer-uri=" + ISSUER,
                "--spring.security.oauth2.resourceserver.jwt.jwk-set-uri=" + identityUrl + "/.well-known/jwks.json",
                "--spring.security.oauth2.resourceserver.jwt.audiences[0]=lms-api",
                "--spring.kafka.bootstrap-servers=" + BROKER,
                "--spring.kafka.consumer.group-id=" + PREFIX,
                "--spring.kafka.consumer.auto-offset-reset=earliest",
                "--spring.kafka.consumer.enable-auto-commit=false",
                "--spring.kafka.consumer.key-deserializer=org.apache.kafka.common.serialization.StringDeserializer",
                "--spring.kafka.consumer.value-deserializer=org.apache.kafka.common.serialization.StringDeserializer",
                "--spring.kafka.producer.key-serializer=org.apache.kafka.common.serialization.StringSerializer",
                "--spring.kafka.producer.value-serializer=org.apache.kafka.common.serialization.StringSerializer",
                "--spring.kafka.producer.acks=all",
                "--lms.course.kafka.commands-topic=" + COMMANDS, "--lms.course.kafka.events-topic=" + EVENTS,
                "--lms.course.kafka.replies-topic=" + REPLIES, "--lms.course.identity-url=" + identityUrl,
                "--lms.course.outbox.relay-delay-ms=200", "--logging.level.org.apache.kafka=WARN");
        url = "http://127.0.0.1:" + application.getEnvironment().getRequiredProperty("local.server.port");
        json = application.getBean(ObjectMapper.class);
        jdbc = application.getBean(JdbcTemplate.class);
        assertEquals(25, jdbc.queryForObject("SELECT COUNT(*) FROM classes", Integer.class), "Expected disposable copy of the original 25 courses.");
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE version IN ('1', '2') AND success = 1", Integer.class));
    }

    @AfterAll
    static void stop() throws Exception {
        try {
            if (application != null) application.close();
            if (identity != null) identity.stop(0);
            HTTP.close();
        } finally {
            if (admin != null) {
                try {
                    admin.deleteTopics(TOPICS).all().get(30, TimeUnit.SECONDS);
                    try {
                        admin.deleteConsumerGroups(List.of(PREFIX)).all().get(10, TimeUnit.SECONDS);
                    } catch (Exception ignored) { /* Group may not yet exist after failed startup. */ }
                } finally {
                    admin.close(Duration.ofSeconds(5));
                }
            }
        }
    }

    @Test
    void fullCatalogueLifecycleAndSaga() throws Exception {
        var seeded = request("GET", "/api/courses", null, null, 200);
        assertEquals(25, seeded.size());
        assertEquals("Jordan Diaz", find(seeded, "id", 1).path("instructor").asString());
        assertEquals(25, request("GET", "/api/v1/courses?size=100", student, null, 200).path("totalElements").asInt());
        assertTrue(request("GET", "/api/v1/courses/categories", student, null, 200).size() > 0);
        request("GET", "/api/v1/courses", null, null, 401);
        request("GET", "/api/v1/courses", token(8, "TEACHER", "wrong-audience"), null, 401);
        request("GET", "/api/v1/courses", token(8, "OTHER", "lms-api"), null, 403);
        request("GET", "/api/v1/courses/mine", student, null, 403);
        request("GET", "/api/classes/teaching", student, null, 403);
        request("GET", "/api/classes/management", student, null, 403);
        assertEquals(25,request("GET","/api/classes/management",administrator,null,200).size());
        assertEquals(25,request("GET","/api/v1/courses/history-catalog",student,null,200).size());
        request("POST", "/api/v1/courses", student, body("Forbidden", START, END), 403);
        request("POST", "/api/v1/courses", teacher, body(" ", START, END), 400);
        request("POST", "/api/v1/courses", teacher, body("Invalid dates", END, START), 400);

        JsonNode created = request("POST", "/api/v1/courses", teacher, body("  Course Test UNIQUE  ", START, END), 201);
        int id = created.path("classId").asInt();
        assertEquals("DRAFT", created.path("courseStatus").asString());
        assertEquals("Course Test UNIQUE", created.path("className").asString());
        assertEquals(8, created.path("teacherId").asInt());
        assertEquals(8, created.path("createdBy").asInt());
        String path = "/api/v1/courses/" + id;
        request("GET", path, teacher, null, 200);
        request("GET", path, administrator, null, 200);
        request("GET", path, other, null, 403);
        request("GET", path, student, null, 403);
        request("GET", "/api/v1/courses/0", teacher, null, 400);
        request("GET", "/api/v1/courses/2000000000", teacher, null, 404);
        request("PUT", "/api/v1/courses/0", teacher, body("x", START, END), 400);
        request("PUT", "/api/v1/courses/2000000000", teacher, body("x", START, END), 404);
        request("PUT", path, other, body("x", START, END), 403);
        request("PATCH", path + "/publish", student, null, 403);
        request("PATCH", path + "/archive", teacher, null, 409);
        request("PATCH", path + "/publish", other, null, 403);
        JsonNode teacherCourses = request("GET", "/api/classes/teaching", teacher, null, 200);
        assertTrue(contains(teacherCourses, "id", id));
        assertTrue(contains(request("GET", "/api/v1/courses/mine", teacher, null, 200), "classId", id));
        assertTrue(contains(request("GET", "/api/v1/courses/mine", administrator, null, 200), "classId", id));
        assertFalse(contains(request("GET", "/api/v1/courses/mine", other, null, 200), "classId", id));
        assertFalse(contains(request("GET", "/api/courses", teacher, null, 200), "id", id));

        // Draft enrollment is rejected; the outbox decision has the original command correlation.
        String draftCommand = command(id, "draft-enrollment", false);
        send("draft-enrollment", draftCommand);
        var draftReply = event(REPLIES, "draft-enrollment", 1).getFirst();
        JsonNode rejected = json.readTree(draftReply.value());
        assertEquals("CourseRejected", rejected.path("eventType").asString());
        assertEquals("COURSE_NOT_PUBLISHED", rejected.path("payload").path("reason").asString());

        JsonNode updated = request("PUT", path, administrator, body("Course Test UNIQUE Edited", START, END), 200);
        assertEquals(1, updated.path("modifiedBy").asInt());
        assertEquals(8, updated.path("teacherId").asInt());
        request("PUT", path, teacher, body("Bad dates", END, START), 400);
        assertEquals("PUBLISHED", request("PATCH", path + "/publish", teacher, null, 200).path("courseStatus").asString());
        request("PATCH", path + "/publish", teacher, null, 409);
        request("GET", path, student, null, 200);
        request("GET", "/api/courses/" + id, student, null, 200);
        JsonNode catalog = request("GET", "/api/courses", teacher, null, 200);
        JsonNode legacy = find(catalog, "id", id);
        assertEquals("Alex Teacher", legacy.path("instructor").asString());
        assertEquals("Alex Teacher", find(request("GET", "/api/courses", null, null, 200), "id", id).path("instructor").asString());
        assertTrue(legacy.path("isActive").asBoolean());
        assertEquals(3, legacy.path("lessons").asInt());
        assertEquals("Course Test UNIQUE Edited", legacy.path("title").asString());
        JsonNode publishedEvent = json.readTree(event(EVENTS, Integer.toString(id), 1).getFirst().value());
        assertEquals("CoursePublished", publishedEvent.path("eventType").asString());
        assertEquals(1, publishedEvent.path("schemaVersion").asInt());
        assertEquals(id, publishedEvent.path("payload").path("courseId").asInt());
        assertDoesNotThrow(() -> UUID.fromString(publishedEvent.path("eventId").asString()));
        assertDoesNotThrow(() -> Instant.parse(publishedEvent.path("occurredAt").asString()));
        assertFalse(publishedEvent.path("traceId").asString().isBlank());

        var page = request("GET", "/api/v1/courses?q=unique&category=Testing&level=BEGINNER&sort=title,desc&size=1", student, null, 200);
        assertEquals(1, page.path("totalElements").asInt());
        assertEquals(id, page.path("content").get(0).path("classId").asInt());
        assertEquals(1, page.path("totalPages").asInt());
        assertEquals(0, request("GET", "/api/v1/courses?q=unique&category=Testing&level=BEGINNER&page=1&size=1", student, null, 200).path("content").size());
        assertEquals(0, request("GET", "/api/v1/courses?q=%27%20OR%201%3D1", student, null, 200).path("totalElements").asInt());
        for (String sort : List.of("title,asc","publishedAt,asc","publishedAt,desc","startDate,asc","startDate,desc","durationHours,asc","durationHours,desc","id,asc","id,desc")) {
            request("GET", "/api/v1/courses?sort=" + sort, student, null, 200);
        }
        for (String query : List.of("page=-1", "size=0", "size=101", "sort=invalid")) {
            request("GET", "/api/v1/courses?" + query, student, null, 400);
        }

        // Published course gives a validated reply; missing course gives a specific rejection.
        String acceptedCommand = command(id, "accepted-enrollment", true);
        send("accepted-enrollment", acceptedCommand);
        var accepted = event(REPLIES, "accepted-enrollment", 1).getFirst();
        JsonNode validated = json.readTree(accepted.value());
        assertEquals("CourseValidated", validated.path("eventType").asString());
        assertEquals("test-saga", validated.path("payload").path("sagaId").asString());
        assertEquals("12", validated.path("payload").path("learnerId").asString());
        send("missing-enrollment", command(2000000000, "missing-enrollment", false));
        assertEquals("COURSE_NOT_FOUND", json.readTree(event(REPLIES, "missing-enrollment", 1).getFirst().value())
                .path("payload").path("reason").asString());
        send("poison", "{not json");
        assertEquals("{not json", event(COMMANDS + ".DLT", "poison", 1).getFirst().value());

        request("PUT", path, teacher, body("Course Test UNIQUE Edit Published", START, END), 200);
        assertEquals("ARCHIVED", request("PATCH", path + "/archive", administrator, null, 200).path("courseStatus").asString());
        request("PATCH", path + "/archive", administrator, null, 409);
        assertEquals("ARCHIVED",find(request("GET","/api/v1/courses/history-catalog",student,null,200),"id",id).path("courseStatus").asString());
        assertEquals("ARCHIVED",find(request("GET","/api/classes/management",administrator,null,200),"id",id).path("courseStatus").asString());
        request("PATCH", path + "/publish", administrator, null, 409);
        request("PUT", path, administrator, body("No editing archives", START, END), 409);
        request("GET", path, student, null, 403);
        request("GET", path, teacher, null, 200);
        assertFalse(contains(request("GET", "/api/courses", null, null, 200), "id", id));
        assertEquals("CourseArchived", json.readTree(event(EVENTS, Integer.toString(id), 2).get(1).value()).path("eventType").asString());
        send("accepted-enrollment", acceptedCommand);
        var duplicate = event(REPLIES, "accepted-enrollment", 2).get(1);
        assertEquals(json.readTree(accepted.value()), json.readTree(duplicate.value()));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM processed_events WHERE event_id = ?",
                Integer.class, json.readTree(acceptedCommand).path("eventId").asString()));

        // Unchanged Project 2 create endpoint immediately publishes; ended courses remain in the catalogue but inactive.
        var old = request("POST", "/api/classes", teacher,
                body("Legacy older course", START.minusYears(1), END.minusYears(1)), 201);
        int legacyId = old.path("id").asInt();
        assertFalse(old.path("isActive").asBoolean());
        assertEquals("PUBLISHED", old.path("courseStatus").asString());
        assertEquals("Alex Teacher", old.path("instructor").asString());
        assertEquals("CoursePublished", json.readTree(event(EVENTS, Integer.toString(legacyId), 1).getFirst().value()).path("eventType").asString());

        // Actual @Transactional proxy: a rollback reverses BOTH lifecycle and outbox row.
        var service = application.getBean(CourseService.class);
        var actor = new CourseActor(8, CourseActor.Role.TEACHER, teacher);
        var rollback = service.create(actor, new CourseRequest("Rollback", "", "Testing", 0, 0, START, END, null), false, null);
        long before = jdbc.queryForObject("SELECT COUNT(*) FROM outbox_events", Long.class);
        var transaction = new TransactionTemplate(application.getBean(PlatformTransactionManager.class));
        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
            service.publish(rollback.classId(), actor);
            throw new IllegalStateException("deliberate rollback");
        }));
        assertEquals("DRAFT", jdbc.queryForObject("SELECT course_status FROM classes WHERE class_id = ?", String.class, rollback.classId()));
        assertEquals(before, jdbc.queryForObject("SELECT COUNT(*) FROM outbox_events", Long.class));

        request("GET", "/v3/api-docs", null, null, 401);
        assertTrue(request("GET", "/v3/api-docs", teacher, null, 200).path("paths").has("/api/v1/courses/{courseId}/publish"));
        var cookie = HttpRequest.newBuilder(URI.create(url + "/api/v1/courses"))
                .header("Cookie", "access_token=" + teacher).GET().build();
        assertEquals(200, HTTP.send(cookie, HttpResponse.BodyHandlers.discarding()).statusCode());
        var untrusted = HttpRequest.newBuilder(URI.create(url + "/api/v1/courses"))
                .header("Cookie", "access_token=" + teacher).header("Origin", "http://untrusted.invalid")
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body("Forbidden", START, END))).build();
        assertEquals(403, HTTP.send(untrusted, HttpResponse.BodyHandlers.discarding()).statusCode());
    }

    private static String token(int id, String role, String audience) throws Exception {
        // Match Identity's actual JWT shape (no status claim).
        var claims = new JWTClaimsSet.Builder().issuer(ISSUER).subject(Integer.toString(id))
                .audience(audience).claim("email", "test-" + id + "@example.invalid").claim("roles", List.of(role))
                .issueTime(new Date()).expirationTime(Date.from(Instant.now().plusSeconds(900))).build();
        var token = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(keys.getKeyID()).build(), claims);
        token.sign(new RSASSASigner(keys));
        return token.serialize();
    }

    private static String body(String title, LocalDate start, LocalDate end) {
        return json.writeValueAsString(Map.of("title", title, "description", "A description",
                "category", "Testing", "lessonCount", 3, "durationHours", 5,
                "startDate", start.toString(), "endDate", end.toString(), "level", "BEGINNER",
                "teacherId", 9999)); // Server must ignore request-supplied ownership.
    }

    private static JsonNode request(String method, String path, String token, String body, int status) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create(url + path)).timeout(Duration.ofSeconds(25));
        if (token != null) builder.header("Authorization", "Bearer " + token);
        if (body != null) builder.header("Content-Type", "application/json");
        builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        var response = HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(status, response.statusCode(), method + " " + path + ": " + response.body());
        return status >= 400 || response.body().isBlank() ? json.createObjectNode() : json.readTree(response.body());
    }

    private static JsonNode find(JsonNode items, String field, int value) {
        for (JsonNode item : items) if (item.path(field).asInt() == value) return item;
        fail("Missing expected course " + value);
        return null;
    }

    private static boolean contains(JsonNode items, String field, int value) {
        for (JsonNode item : items) if (item.path(field).asInt() == value) return true;
        return false;
    }

    private static String command(int course, String enrollment, boolean correlation) {
        var data = json.createObjectNode().put("eventId", UUID.randomUUID().toString())
                .put("eventType", correlation ? "ValidateCourseCommand" : "ValidateCourse")
                .put("schemaVersion", 1).put("traceId", "test-trace").put("occurredAt", Instant.now().toString());
        var payload = data.putObject("payload").put("courseId", course).put("enrollmentId", enrollment);
        if (correlation) payload.put("sagaId", "test-saga").put("learnerId", 12);
        return data.toString();
    }

    @SuppressWarnings("unchecked")
    private static void send(String key, String message) throws Exception {
        KafkaTemplate<String, String> kafka = application.getBean(KafkaTemplate.class);
        kafka.send(COMMANDS, key, message).get(20, TimeUnit.SECONDS);
    }

    private static List<ConsumerRecord<String, String>> event(String topic, String key, int count) {
        var found = new ArrayList<ConsumerRecord<String, String>>();
        try (var consumer = new KafkaConsumer<String, String>(Map.of(
                "bootstrap.servers", BROKER, "enable.auto.commit", false,
                "key.deserializer", StringDeserializer.class, "value.deserializer", StringDeserializer.class))) {
            var partition = new TopicPartition(topic, 0);
            consumer.assign(List.of(partition));
            consumer.seekToBeginning(List.of(partition));
            long deadline = System.nanoTime() + Duration.ofSeconds(35).toNanos();
            while (System.nanoTime() < deadline && found.size() < count) {
                for (var record : consumer.poll(Duration.ofMillis(500))) {
                    if (key.equals(record.key())) found.add(record);
                }
            }
        }
        assertTrue(found.size() >= count, "Expected " + count + " record(s) for " + key + " on " + topic);
        return found;
    }
}
