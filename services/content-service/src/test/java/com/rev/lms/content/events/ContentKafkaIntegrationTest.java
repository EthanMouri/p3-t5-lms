package com.rev.lms.content.events;

import com.rev.lms.content.configuration.ContentKafkaConfiguration;
import com.rev.lms.content.repository.ContentOutboxRepository.PendingEvent;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.bson.Document;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.MessageListener;
import static org.junit.jupiter.api.Assertions.*;

/** Uses only disposable topics and an isolated consumer group, never the real application topics. */
@EnabledIfEnvironmentVariable(named = "RUN_CONTENT_KAFKA_TESTS", matches = "true")
class ContentKafkaIntegrationTest {
    private static final String BROKER = "127.0.0.1:9092";
    private static final String PREFIX = "lms.content.wave7-test-" + UUID.randomUUID();
    private static final String PUBLISH_TOPIC = PREFIX + "-publish";
    private static final String FAILURE_TOPIC = PREFIX + "-failure";
    private static final String DEAD_LETTER_TOPIC = FAILURE_TOPIC + ".DLT";
    private static final List<String> TOPICS = List.of(PUBLISH_TOPIC, FAILURE_TOPIC, DEAD_LETTER_TOPIC);
    private static Admin admin;
    private static DefaultKafkaProducerFactory<String,String> producerFactory;
    private static KafkaTemplate<String,String> template;

    @BeforeAll
    static void setup() throws Exception {
        admin = Admin.create(Map.of("bootstrap.servers", BROKER));
        admin.createTopics(TOPICS.stream().map(topic -> new NewTopic(topic, 1, (short) 1)).toList())
                .all().get(25, TimeUnit.SECONDS);
        producerFactory = new DefaultKafkaProducerFactory<>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, BROKER,
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.ACKS_CONFIG, "all",
                ProducerConfig.MAX_BLOCK_MS_CONFIG, 10000));
        template = new KafkaTemplate<>(producerFactory);
    }

    @AfterAll
    static void cleanup() throws Exception {
        try {
            if (producerFactory != null) producerFactory.destroy();
        } finally {
            if (admin != null) {
                try {
                    admin.deleteTopics(TOPICS).all().get(25, TimeUnit.SECONDS);
                    // The listener test uses a disposable group. Never delete the application's group.
                    try {
                        admin.deleteConsumerGroups(List.of(PREFIX + "-consumer")).all().get(10, TimeUnit.SECONDS);
                    } catch (Exception ignored) { /* Group may not have been created on a failed setup. */ }
                } finally {
                    admin.close(Duration.ofSeconds(5));
                }
            }
        }
    }

    @Test
    void publisherSendsOriginalEnvelopeWithLearnerPartitionKey() {
        String eventId = UUID.randomUUID().toString();
        String message = new Document("eventId", eventId).append("eventType", "LessonCompleted")
                .append("occurredAt", Instant.now().toString()).append("schemaVersion", 1)
                .append("traceId", "test-trace")
                .append("payload", new Document("courseId", 25).append("learnerId", 12)
                        .append("lessonId", UUID.randomUUID().toString())).toJson();
        new ContentEventPublisher(template, PUBLISH_TOPIC).publish(new PendingEvent(eventId, "12", message));
        var received = readOne(PUBLISH_TOPIC);
        assertEquals("12", received.key());
        assertEquals(message, received.value());
        assertEquals(eventId, Document.parse(received.value()).getString("eventId"));
    }

    @Test
    void failedRecordRetriesThreeTimesThenReachesDeadLetterTopic() {
        var consumerFactory = new DefaultKafkaConsumerFactory<String,String>(consumerProperties(PREFIX + "-consumer"));
        var factory = new ContentKafkaConfiguration().contentCourseEventsKafkaListenerContainerFactory(consumerFactory, template);
        var container = factory.createContainer(FAILURE_TOPIC);
        container.getContainerProperties().setGroupId(PREFIX + "-consumer");
        AtomicInteger attempts = new AtomicInteger();
        container.setupMessageListener((MessageListener<String,String>) record -> {
            attempts.incrementAndGet();
            throw new IllegalStateException("Deliberate isolated test failure");
        });
        try {
            container.start();
            new ContentEventPublisher(template, FAILURE_TOPIC).publish(new PendingEvent("isolated-test", "25", "{\"test\":true}"));
            ConsumerRecord<String,String> failed = readOne(DEAD_LETTER_TOPIC);
            assertEquals("25", failed.key());
            assertEquals("{\"test\":true}", failed.value());
            assertEquals(4, attempts.get());
        } finally {
            container.stop();
        }
    }

    private static Map<String,Object> consumerProperties(String group) {
        return Map.of(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, BROKER,
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.GROUP_ID_CONFIG, group,
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
    }

    private static ConsumerRecord<String,String> readOne(String topic) {
        try (KafkaConsumer<String,String> consumer = new KafkaConsumer<>(consumerProperties(PREFIX + "-manual"))) {
            TopicPartition partition = new TopicPartition(topic, 0);
            consumer.assign(List.of(partition));
            consumer.seekToBeginning(List.of(partition));
            long deadline = System.nanoTime() + Duration.ofSeconds(25).toNanos();
            while (System.nanoTime() < deadline) {
                for (var record : consumer.poll(Duration.ofMillis(500))) {
                    return record;
                }
            }
            throw new AssertionError("No message arrived on temporary topic " + topic);
        }
    }
}
