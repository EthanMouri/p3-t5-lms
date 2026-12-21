package com.rev.lms.content.repository;

import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

/** Writes to the existing content_db.outbox_events collection inside the business transaction. */
@Repository
public class ContentOutboxRepository {
    public record PendingEvent(String eventId, String learnerKey, String envelope) {}

    private final MongoTemplate mongo;
    private final String collection;

    // Tests supply an isolated temporary collection so no synthetic events can be relayed.
    public ContentOutboxRepository(MongoTemplate mongo,
                                   @Value("${lms.content.outbox.collection:outbox_events}") String collection) {
        this.mongo = mongo;
        this.collection = collection;
    }

    public void recordCompletion(int courseId, int learnerId, String lessonId,
                                 int completedLessons, int totalLessons, boolean courseCompletedNow) {
        Date now = new Date();
        String traceId = MDC.get("traceId");
        if (traceId == null || !traceId.matches("[a-fA-F0-9]{32}")) {
            traceId = UUID.randomUUID().toString().replace("-", "");
        }
        Document progress = new Document("courseId", courseId)
                .append("progressRevision", progressRevision(courseId))
                .append("learnerId", learnerId)
                .append("completedLessons", completedLessons)
                .append("totalLessons", totalLessons);
        append(learnerId, "LessonCompleted", new Document(progress).append("lessonId", lessonId),
                now, traceId, 0);
        if (courseCompletedNow) {
            append(learnerId, "CourseCompleted", new Document(progress), now, traceId, 1);
        }
    }

    public void recordReversal(int courseId,int learnerId,String lessonId,int completedLessons,int totalLessons,boolean courseReopened) {
        Date now=new Date();
        String traceId=UUID.randomUUID().toString().replace("-","");
        Document progress=new Document("courseId",courseId).append("progressRevision",progressRevision(courseId)).append("learnerId",learnerId)
                .append("completedLessons",completedLessons).append("totalLessons",totalLessons);
        append(learnerId,"LessonCompletionRevoked",new Document(progress).append("lessonId",lessonId),now,traceId,0);
        if (courseReopened) append(learnerId,"CourseCompletionRevoked",progress,now,traceId,1);
    }

    private long progressRevision(int courseId) {
        Document row=mongo.findOne(Query.query(Criteria.where("class_id").is(courseId)),Document.class,"course_references");
        Number revision=row==null?null:row.get("organization_revision",Number.class);
        return revision==null?0:revision.longValue();
    }

    public void recordRequirements(int courseId, List<Integer> completeLearners) {
        Document progress=new Document("courseId",courseId)
                .append("progressRevision",progressRevision(courseId))
                .append("completedLearnerIds",completeLearners);
        append(courseId,"CourseRequirementsChanged",progress,new Date(),
                UUID.randomUUID().toString().replace("-",""),0);
    }

    private void append(int learnerId, String type, Document payload, Date now, String traceId, int sequence) {
        String id = UUID.randomUUID().toString();
        mongo.insert(new Document("_id", id).append("event_id", id)
                .append("aggregate_type", type.equals("CourseRequirementsChanged") ? "COURSE" : "LEARNER").append("aggregate_id", Integer.toString(learnerId))
                .append("event_type", type).append("payload", payload)
                .append("schema_version", 1).append("trace_id", traceId).append("event_sequence", sequence)
                .append("status", "NEW").append("created_at", now).append("sent_at", null), collection);
    }

    public List<PendingEvent> pending(int limit) {
        Query query = Query.query(Criteria.where("status").is("NEW"))
                .with(Sort.by("created_at", "event_sequence", "_id")).limit(limit);
        return mongo.find(query, Document.class, collection).stream().map(this::toPending).toList();
    }

    private PendingEvent toPending(Document row) {
        String eventId = row.getString("event_id");
        String key = row.getString("aggregate_id");
        Document envelope = new Document("eventId", eventId)
                .append("eventType", row.getString("event_type"))
                .append("occurredAt", row.getDate("created_at").toInstant().toString())
                .append("schemaVersion", row.getInteger("schema_version"))
                .append("traceId", row.getString("trace_id"))
                .append("payload", row.get("payload", Document.class));
        return new PendingEvent(eventId, key, envelope.toJson());
    }

    /** Send acknowledgement must be received before marking NEW -> SENT. */
    public void markSent(String eventId) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(eventId).and("status").is("NEW")),
                new Update().set("status", "SENT").set("sent_at", new Date()), Document.class, collection);
    }
}
