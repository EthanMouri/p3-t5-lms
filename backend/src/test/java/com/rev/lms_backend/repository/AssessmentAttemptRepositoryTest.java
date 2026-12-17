package com.rev.lms_backend.repository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.mongodb.MongoClientSettings;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.result.UpdateResult;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AssessmentAttemptRepositoryTest {
    private AssessmentMongoStore store;
    private MongoCollection<Document> collection;
    private FindIterable<Document> query;
    private AssessmentAttemptRepository repository;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        store = mock(AssessmentMongoStore.class);
        collection = mock(MongoCollection.class);
        query = mock(FindIterable.class);
        repository = new AssessmentAttemptRepository(store);

        when(store.collection("assessment_attempts")).thenReturn(collection);
        when(collection.find(any(Bson.class))).thenReturn(query);
        when(query.sort(any(Bson.class))).thenReturn(query);
        when(query.limit(anyInt())).thenReturn(query);
        when(query.into(anyList())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void readsAreScopedAndHistoriesAreSorted() {
        Document attempt = new Document("_id", "attempt");
        when(collection.countDocuments(any(Bson.class))).thenReturn(2L);
        when(query.first()).thenReturn(attempt);
        assertSame(attempt, repository.owned("attempt", 12, 4));
        assertSame(attempt, repository.find("attempt"));
        assertSame(attempt, repository.active(12, 4));
        assertSame(attempt, repository.byRequest(12, 4, "request"));
        assertEquals(2L, repository.count(12, 4));

        List<Document> attempts = List.of(attempt);
        when(query.into(anyList())).thenAnswer(call -> {
            List<Document> results = call.getArgument(0);
            results.addAll(attempts);
            return results;
        });
        assertEquals(attempts, repository.forStudent(9, 4));
        assertEquals(attempts, repository.ownedHistory(12, 4));
        assertEquals(attempts, repository.forAssessment(12));
        verify(query, times(3)).sort(any(Bson.class));
    }

    @Test
    void insertsAttemptAndUpdatesAnswersOnlyBeforeDeadline() {
        Document attempt = new Document("_id", "attempt");
        repository.insert(attempt);
        verify(collection).insertOne(attempt);

        Instant now = Instant.parse("2026-12-01T10:00:00Z");
        Document updated = new Document("_id", "attempt");
        when(collection.findOneAndUpdate(
                        any(Bson.class), any(Bson.class), any(FindOneAndUpdateOptions.class)))
                .thenReturn(updated);
        assertSame(updated, repository.saveAnswers(
                "attempt", 4, 3, Map.of("q1", "a1"), now));

        var filter = org.mockito.ArgumentCaptor.forClass(Bson.class);
        var update = org.mockito.ArgumentCaptor.forClass(Bson.class);
        var options = org.mockito.ArgumentCaptor.forClass(FindOneAndUpdateOptions.class);
        verify(collection)
                .findOneAndUpdate(filter.capture(), update.capture(), options.capture());
        Document filterDocument = asDocument(filter.getValue());
        assertTrue(filterDocument.toJson().contains("IN_PROGRESS"));
        assertTrue(filterDocument.toJson().contains("\"student_id\": 4"));
        assertTrue(filterDocument.toJson().contains("deadline_at"));
        assertTrue(filterDocument.toJson().contains(now.toString()));
        Document updateDocument = asDocument(update.getValue());
        Document set = updateDocument.get("$set", Document.class);
        assertEquals(Map.of("q1", "a1"), set.get("answers", Document.class));
        assertEquals(4, set.getInteger("modified_by"));
        assertEquals(1, updateDocument.get("$inc", Document.class).getInteger("answer_revision"));
        assertEquals(com.mongodb.client.model.ReturnDocument.AFTER, options.getValue().getReturnDocument());
    }

    @Test
    void finishPersistsFinalGradeAndExpiryStateAtomically() {
        Instant submitted = Instant.parse("2026-12-01T10:03:00Z");
        Instant now = Instant.parse("2026-12-01T10:04:00Z");
        when(collection.findOneAndUpdate(
                        any(Bson.class), any(Bson.class), any(FindOneAndUpdateOptions.class)))
                .thenReturn(new Document("status", "SUBMITTED"));

        assertEquals(
                "SUBMITTED",
                repository.finish(
                                "attempt",
                                2,
                                Map.of("q1", "answer"),
                                3,
                                4,
                                submitted,
                                now,
                                true)
                        .getString("status"));

        var update = org.mockito.ArgumentCaptor.forClass(Bson.class);
        verify(collection)
                .findOneAndUpdate(
                        any(Bson.class),
                        update.capture(),
                        any(FindOneAndUpdateOptions.class));
        Document document = asDocument(update.getValue()).get("$set", Document.class);
        assertEquals("SUBMITTED", document.getString("status"));
        assertEquals(3, document.getInteger("earned_points"));
        assertEquals(4, document.getInteger("total_points"));
        assertEquals(true, document.getBoolean("expired"));
        assertEquals(false, document.getBoolean("grade_synced"));
        assertEquals(Date.from(submitted), document.getDate("submitted_at"));
        assertEquals(Date.from(now), document.getDate("graded_at"));
        assertEquals(Map.of("q1", "answer"), document.get("answers", Document.class));
    }

    @Test
    void expiryAndUnsyncedQueriesAreBoundedAndMarkingSyncedIsScoped() {
        Instant now = Instant.parse("2026-12-01T10:00:00Z");
        repository.expired(now);
        repository.unsynced();
        verify(query, times(2)).limit(100);

        Document synced = new Document("_id", "attempt")
                .append("modified_at", Date.from(now))
                .append("feedback", "Reviewed");
        repository.markSynced(synced);
        verify(collection).updateOne(any(Bson.class), any(Bson.class));
    }

    @Test
    void feedbackReportsWhetherTheSubmittedAttemptMatched() {
        Instant now = Instant.parse("2026-12-01T10:00:00Z");
        when(collection.updateOne(any(Bson.class), any(Bson.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null))
                .thenReturn(UpdateResult.acknowledged(0, 0L, null));

        assertTrue(repository.feedback("attempt", 12, 4, "Good work", 8, now));
        assertFalse(repository.feedback("missing", 12, 4, "Good work", 8, now));

        var filter = org.mockito.ArgumentCaptor.forClass(Bson.class);
        var update = org.mockito.ArgumentCaptor.forClass(Bson.class);
        verify(collection, times(2)).updateOne(filter.capture(), update.capture());
        assertTrue(asDocument(filter.getAllValues().getFirst()).toJson().contains("SUBMITTED"));
        Document set = asDocument(update.getAllValues().getFirst()).get("$set", Document.class);
        assertEquals("Good work", set.getString("feedback"));
        assertEquals(8, set.getInteger("modified_by"));
        assertEquals(Date.from(now), set.getDate("modified_at"));
        assertEquals(false, set.getBoolean("grade_synced"));
    }

    private Document asDocument(Bson bson) {
        return Document.parse(
                bson.toBsonDocument(Document.class, MongoClientSettings.getDefaultCodecRegistry())
                        .toJson());
    }
}
