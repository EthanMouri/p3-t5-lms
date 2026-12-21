package com.rev.lms.course.events;

import com.rev.lms.course.repository.CourseOutboxRepository;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Mark sent only after acknowledgement. A crash may redeliver the same event ID; consumers deduplicate. */
@Component
public class CourseOutboxRelay {
    private final CourseOutboxRepository outbox;
    private final KafkaTemplate<String, String> kafka;
    private final String lifecycleTopic;
    private final String repliesTopic;
    public CourseOutboxRelay(CourseOutboxRepository outbox, KafkaTemplate<String, String> kafka,
                            @Value("${lms.course.kafka.events-topic:lms.course.events}") String lifecycleTopic,
                            @Value("${lms.course.kafka.replies-topic:lms.saga.enrollment.replies}") String repliesTopic) {
        this.outbox = outbox;
        this.kafka = kafka;
        this.lifecycleTopic = lifecycleTopic;
        this.repliesTopic = repliesTopic;
    }

    @Scheduled(fixedDelayString = "${lms.course.outbox.relay-delay-ms:1000}",
               initialDelayString = "${lms.course.outbox.relay-delay-ms:1000}")
    @Transactional
    public void publishPending() {
        for (var event : outbox.pending()) {
            String topic = "Course".equals(event.aggregateType()) ? lifecycleTopic : repliesTopic;
            try {
                kafka.send(topic, event.aggregateId(), event.envelope()).get(15, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Course event publication interrupted.", interrupted);
            } catch (ExecutionException | TimeoutException failure) {
                throw new IllegalStateException("Course event publication not acknowledged.", failure);
            }
            outbox.sent(event.eventId());
        }
    }
}
