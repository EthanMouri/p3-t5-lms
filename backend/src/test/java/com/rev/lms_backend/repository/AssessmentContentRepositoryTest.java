package com.rev.lms_backend.repository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.mongodb.MongoClientSettings;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.result.UpdateResult;
import java.util.List;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AssessmentContentRepositoryTest {
    private AssessmentMongoStore store;
    private MongoCollection<Document> collection;
    private FindIterable<Document> query;
    private AssessmentContentRepository repository;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        store = mock(AssessmentMongoStore.class);
        collection = mock(MongoCollection.class);
        query = mock(FindIterable.class);
        repository = new AssessmentContentRepository(store);

        when(store.collection("assessments_mongo")).thenReturn(collection);
        when(collection.find(any(Bson.class))).thenReturn(query);
        when(query.projection(any(Bson.class))).thenReturn(query);
    }

    @Test
    void readsOneAssessmentAndCompactCourseSummaries() {
        Document assessment = new Document("assessment_id", 7);
        when(query.first()).thenReturn(assessment);
        assertSame(assessment, repository.find(7));

        Document summary = new Document("assessment_id", 7)
                .append("draft_summary", new Document("assessment_name", "Draft"));
        when(query.into(anyList())).thenAnswer(call -> {
            List<Document> results = call.getArgument(0);
            results.add(summary);
            return results;
        });
        assertEquals(List.of(summary), repository.summaries(2));

        var projection = org.mockito.ArgumentCaptor.forClass(Bson.class);
        verify(query).projection(projection.capture());
        Document projected = Document.parse(
                projection.getValue()
                        .toBsonDocument(Document.class, MongoClientSettings.getDefaultCodecRegistry())
                        .toJson());
        assertEquals(1, projected.getInteger("draft_summary"));
        assertFalse(projected.containsKey("draft"));
    }

    @Test
    void insertsAndRemovesOnlyUncommittedVersionOneDocuments() {
        Document assessment = new Document("assessment_id", 7);
        repository.insert(assessment);
        verify(collection).insertOne(assessment);

        repository.removeUncommitted("assessment-uuid");
        var filter = org.mockito.ArgumentCaptor.forClass(Bson.class);
        verify(collection).deleteOne(filter.capture());
        String filterJson = filter.getValue()
                .toBsonDocument(Document.class, MongoClientSettings.getDefaultCodecRegistry())
                .toJson();
        assertTrue(filterJson.contains("assessment-uuid"));
        assertTrue(filterJson.contains("version"));
    }

    @Test
    void replaceAndRestoreAreGuardedByExpectedVersions() {
        when(collection.replaceOne(any(Bson.class), any(Document.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null))
                .thenReturn(UpdateResult.acknowledged(0, 0L, null));
        Document replacement = new Document("assessment_id", 7).append("version", 4);

        assertTrue(repository.replace(7, 3, replacement));
        assertFalse(repository.restore(7, 4, new Document("version", 3)));

        var filters = org.mockito.ArgumentCaptor.forClass(Bson.class);
        verify(collection, times(2)).replaceOne(filters.capture(), any(Document.class));
        assertTrue(filters.getAllValues().getFirst()
                .toBsonDocument(Document.class, MongoClientSettings.getDefaultCodecRegistry())
                .toJson().contains("\"version\": 3"));
        assertTrue(filters.getAllValues().get(1)
                .toBsonDocument(Document.class, MongoClientSettings.getDefaultCodecRegistry())
                .toJson().contains("\"version\": 4"));
    }
}
