/** Checks published-only projections, scoped filters, and readable Mongo failures. */
package com.rev.lms_backend.repository;
import com.mongodb.MongoException;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class LessonMongoRepositoryTest {
    MongoCollection<Document> collection; FindIterable<Document> query; LessonMongoRepository repository;
    @SuppressWarnings("unchecked") @BeforeEach void setup() {
        collection=mock(MongoCollection.class); query=mock(FindIterable.class); repository=new LessonMongoRepository(collection);
        when(collection.find(any(Bson.class))).thenReturn(query); when(query.projection(any(Bson.class))).thenReturn(query);
    }
    @Test void readsPublishedSnapshotWithoutDraftAndScopesFilter() {
        when(query.first()).thenReturn(new Document("_id","d0ee025f-a0ab-484b-aa25-cbc28e6249c2").append("published",new Document("name","Published title")));
        assertEquals("Published title",repository.findPublished(2,"d0ee025f-a0ab-484b-aa25-cbc28e6249c2").orElseThrow().get("name"));
        ArgumentCaptor<Bson> projection=ArgumentCaptor.forClass(Bson.class); verify(query).projection(projection.capture());
        Document fields=Document.parse(projection.getValue().toBsonDocument(Document.class,MongoClientSettings.getDefaultCodecRegistry()).toJson());
        assertEquals(1,fields.getInteger("published")); assertFalse(fields.containsKey("draft"));
        ArgumentCaptor<Bson> filter=ArgumentCaptor.forClass(Bson.class); verify(collection).find(filter.capture());
        Document actual=Document.parse(filter.getValue().toBsonDocument(Document.class,MongoClientSettings.getDefaultCodecRegistry()).toJson());
        assertEquals(new Document("$and",List.of(new Document("_id","d0ee025f-a0ab-484b-aa25-cbc28e6249c2"),new Document("class_id",2),new Document("deleted_at",null))),actual);
    }
    @Test void unpublishedSnapshotIsNotReturned() {
        when(query.first()).thenReturn(new Document("published",null)); assertTrue(repository.findPublished(2,"d0ee025f-a0ab-484b-aa25-cbc28e6249c2").isEmpty());
    }
    @Test void publishedSnapshotRequiresAStringTitle() {
        when(query.first()).thenReturn(
                new Document("published",new Document("name",42)),
                new Document("published",new Document("name"," ")));

        assertTrue(repository.findPublished(2,"lesson").isEmpty());
        assertTrue(repository.findPublished(2,"lesson").isEmpty());
    }
    @Test void absentDocumentIsNotReturned() {
        when(query.first()).thenReturn(null); assertTrue(repository.findPublished(2,"d0ee025f-a0ab-484b-aa25-cbc28e6249c2").isEmpty());
    }
    @Test void batchTitlesSkipUnpublishedAndSelectOnlyPublishedNames() {
        when(query.into(org.mockito.ArgumentMatchers.<Document>anyList())).thenAnswer(call->{
            List<Document> result=call.getArgument(0);
            result.add(new Document("_id","d0ee025f-a0ab-484b-aa25-cbc28e6249c2").append("published",new Document("name","First")));
            result.add(new Document("_id","b4a71b11-4b9f-4231-a5e5-eda5e38e2ccc").append("published",null));
            result.add(new Document("_id","third").append("published",new Document("name",42)));
            result.add(new Document("_id","fourth").append("published",new Document("name"," ")));
            return result;
        });
        assertEquals(Map.of("d0ee025f-a0ab-484b-aa25-cbc28e6249c2","First"),repository.findPublishedTitles(2,List.of("d0ee025f-a0ab-484b-aa25-cbc28e6249c2","b4a71b11-4b9f-4231-a5e5-eda5e38e2ccc")));
        ArgumentCaptor<Bson> projection=ArgumentCaptor.forClass(Bson.class);verify(query).projection(projection.capture());
        Document actual=Document.parse(projection.getValue().toBsonDocument(Document.class,MongoClientSettings.getDefaultCodecRegistry()).toJson());
        assertEquals(1,actual.getInteger("published.name"));assertFalse(actual.containsKey("draft"));
    }
    @Test void emptyIdListDoesNotQueryMongo() {
        assertTrue(repository.findPublishedTitles(2,List.of()).isEmpty());verifyNoInteractions(collection);
    }
    @Test void missingConfigurationReportsServiceUnavailableOnRead() {
        LessonMongoRepository unavailable=new LessonMongoRepository("");
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,assertThrows(ResponseStatusException.class,()->unavailable.findPublished(2,"d0ee025f-a0ab-484b-aa25-cbc28e6249c2")).getStatusCode());
        unavailable.close();
    }
    @Test void connectionFailureDoesNotDiscloseCredentials() {
        when(query.first()).thenThrow(new MongoException("secret connection detail"));
        ResponseStatusException error=assertThrows(ResponseStatusException.class,()->repository.findPublished(2,"d0ee025f-a0ab-484b-aa25-cbc28e6249c2"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,error.getStatusCode());assertFalse(error.getReason().contains("secret"));
    }
    @Test void insertFillsAllAuditKeysFromServerAndAuthor() {
        Date before=new Date();
        Document created=repository.insertLesson(2,"dc20fddb-b01e-444a-9f83-5e98558463c5",
            "d0ee025f-a0ab-484b-aa25-cbc28e6249c2",Map.of("name","Lesson"),false,1);
        assertEquals(1,created.getInteger("created_by"));assertInstanceOf(Date.class,created.get("created_at"));
        assertFalse(created.getDate("created_at").before(before));assertTrue(created.containsKey("modified_at"));
        assertTrue(created.containsKey("modified_by"));assertNull(created.get("modified_at"));assertNull(created.get("modified_by"));
        assertNull(created.get("published"));verify(collection).insertOne(created);
    }
    @Test void publishOnInsertCopiesTheInitialContentIntoThePublishedSnapshot() {
        Map<String,Object> content=Map.of("name","Published lesson");

        Document created=repository.insertLesson(2,"module","lesson",content,true,1);

        assertEquals(new Document(content),created.get("published",Document.class));
        assertEquals(new Document(content),created.get("draft",Document.class));
    }
    @Test void draftSaveUpdatesModifierAndVersionWithoutChangingCreationOrPublished() {
        when(collection.findOneAndUpdate(any(Bson.class),any(Bson.class),any(com.mongodb.client.model.FindOneAndUpdateOptions.class)))
            .thenReturn(new Document("version",2));
        repository.saveLesson(2,"d0ee025f-a0ab-484b-aa25-cbc28e6249c2",1,Map.of("name","Changed draft"),false,7);
        ArgumentCaptor<Bson> update=ArgumentCaptor.forClass(Bson.class);
        ArgumentCaptor<Bson> filter=ArgumentCaptor.forClass(Bson.class);
        verify(collection).findOneAndUpdate(filter.capture(),update.capture(),any(com.mongodb.client.model.FindOneAndUpdateOptions.class));
        Document actual=Document.parse(update.getValue().toBsonDocument(Document.class,MongoClientSettings.getDefaultCodecRegistry()).toJson());
        Document values=actual.get("$set",Document.class);
        assertEquals(7,values.getInteger("modified_by"));assertInstanceOf(Date.class,values.get("modified_at"));
        assertFalse(values.containsKey("created_at"));assertFalse(values.containsKey("created_by"));assertFalse(values.containsKey("published"));
        assertEquals(1,actual.get("$inc",Document.class).getInteger("version"));
        Document where=Document.parse(filter.getValue().toBsonDocument(Document.class,MongoClientSettings.getDefaultCodecRegistry()).toJson());
        assertTrue(where.toJson().contains("version"));assertTrue(where.toJson().contains("class_id"));
    }
    @Test void publishSetsPublishedSnapshotInTheSameUpdate() {
        when(collection.findOneAndUpdate(any(Bson.class),any(Bson.class),any(com.mongodb.client.model.FindOneAndUpdateOptions.class)))
            .thenReturn(new Document("version",2));
        repository.saveLesson(2,"d0ee025f-a0ab-484b-aa25-cbc28e6249c2",1,Map.of("name","Published"),true,1);
        ArgumentCaptor<Bson> update=ArgumentCaptor.forClass(Bson.class);
        verify(collection).findOneAndUpdate(any(Bson.class),update.capture(),any(com.mongodb.client.model.FindOneAndUpdateOptions.class));
        Document actual=Document.parse(update.getValue().toBsonDocument(Document.class,MongoClientSettings.getDefaultCodecRegistry()).toJson());
        Document values=actual.get("$set",Document.class);assertEquals(values.get("draft"),values.get("published"));
    }
    @Test void staleVersionReturnsConflictInsteadOfOverwriting() {
        when(collection.findOneAndUpdate(any(Bson.class),any(Bson.class),any(com.mongodb.client.model.FindOneAndUpdateOptions.class))).thenReturn(null);
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,
            ()->repository.saveLesson(2,"d0ee025f-a0ab-484b-aa25-cbc28e6249c2",1,Map.of("name","Old"),false,1)).getStatusCode());
    }

    @Test void editorSummaryPipelineReturnsStatusWithoutReturningBodies() {
        @SuppressWarnings("unchecked") var aggregate=mock(com.mongodb.client.AggregateIterable.class);
        when(collection.aggregate(anyList())).thenReturn(aggregate);
        when(aggregate.into(anyList())).thenAnswer(call->{
            List<Document> list=call.getArgument(0);
            list.add(new Document("_id","id").append("title","Draft title").append("status","Draft changes"));return list;
        });
        var result=repository.findEditorSummaries(2,List.of("id"));
        assertEquals("Draft changes",result.get("id").status());assertEquals("Draft title",result.get("id").title());
        @SuppressWarnings("unchecked") ArgumentCaptor<List<Document>> pipeline=ArgumentCaptor.forClass(List.class);
        verify(collection).aggregate(pipeline.capture());
        var match=pipeline.getValue().getFirst().get("$match",Document.class);
        assertEquals(2,match.getInteger("class_id"));assertTrue(match.containsKey("deleted_at"));
        var fields=pipeline.getValue().get(1).get("$project",Document.class);
        assertEquals(Set.of("_id","title","status"),fields.keySet());assertTrue(fields.toJson().contains("Draft changes"));
    }
    @Test void editorSummariesSkipTitlesThatAreNotNonblankStrings() {
        @SuppressWarnings("unchecked") var aggregate=mock(com.mongodb.client.AggregateIterable.class);
        when(collection.aggregate(anyList())).thenReturn(aggregate);
        when(aggregate.into(anyList())).thenAnswer(call->{
            List<Document> result=call.getArgument(0);
            result.add(new Document("_id","numeric").append("title",42).append("status","Draft"));
            result.add(new Document("_id","blank").append("title"," ").append("status","Draft"));
            return result;
        });

        assertTrue(repository.findEditorSummaries(2,List.of("numeric","blank")).isEmpty());
    }

    @Test void moveChangesOnlyLocationAndModifierMetadata() {
        when(collection.findOneAndUpdate(any(Bson.class),any(Bson.class),any(com.mongodb.client.model.FindOneAndUpdateOptions.class)))
            .thenReturn(new Document("version",4));
        repository.moveLesson(2,"id",3,"target",7);
        ArgumentCaptor<Bson> filter=ArgumentCaptor.forClass(Bson.class),update=ArgumentCaptor.forClass(Bson.class);
        verify(collection).findOneAndUpdate(filter.capture(),update.capture(),any(com.mongodb.client.model.FindOneAndUpdateOptions.class));
        Document values=Document.parse(update.getValue().toBsonDocument(Document.class,MongoClientSettings.getDefaultCodecRegistry()).toJson()).get("$set",Document.class);
        assertEquals(Set.of("module_id","modified_at","modified_by"),values.keySet());assertEquals("target",values.getString("module_id"));
        assertEquals(7,values.getInteger("modified_by"));assertInstanceOf(Date.class,values.get("modified_at"));
        String where=filter.getValue().toBsonDocument(Document.class,MongoClientSettings.getDefaultCodecRegistry()).toJson();
        assertTrue(where.contains("version"));assertTrue(where.contains("deleted_at"));
    }

    @Test void deletionIsAnArchiveRatherThanPermanentDocumentRemoval() {
        when(collection.findOneAndUpdate(any(Bson.class),any(Bson.class),any(com.mongodb.client.model.FindOneAndUpdateOptions.class)))
            .thenReturn(new Document("version",4));
        repository.archiveLesson(2,"id",3,7);
        ArgumentCaptor<Bson> update=ArgumentCaptor.forClass(Bson.class);
        verify(collection).findOneAndUpdate(any(Bson.class),update.capture(),any(com.mongodb.client.model.FindOneAndUpdateOptions.class));
        Document values=Document.parse(update.getValue().toBsonDocument(Document.class,MongoClientSettings.getDefaultCodecRegistry()).toJson()).get("$set",Document.class);
        assertInstanceOf(Date.class,values.get("deleted_at"));assertEquals(7,values.getInteger("deleted_by"));
        assertFalse(values.containsKey("draft"));assertFalse(values.containsKey("published"));verify(collection,never()).deleteOne(any(Bson.class));
    }

    @Test void compensationDoesNotReplaceANewerVersion() {
        when(collection.replaceOne(any(Bson.class),any(Document.class)))
            .thenReturn(com.mongodb.client.result.UpdateResult.acknowledged(0,0L,null));
        assertFalse(repository.restoreAfterSqlFailure(2,"id",4,new Document("version",3)));
        ArgumentCaptor<Bson> filter=ArgumentCaptor.forClass(Bson.class);
        verify(collection).replaceOne(filter.capture(),any(Document.class));
        assertTrue(filter.getValue().toBsonDocument(Document.class,MongoClientSettings.getDefaultCodecRegistry()).toJson().contains("4"));
    }

    @Test void creationDatesSkipDocumentsWithoutTimestamps() {
        when(query.into(org.mockito.ArgumentMatchers.<Document>anyList())).thenAnswer(call -> {
            List<Document> result = call.getArgument(0);
            result.add(new Document("_id", "one").append("created_at", new Date(1000)));
            result.add(new Document("_id", "two").append("created_at", null));
            return result;
        });

        assertEquals(Instant.ofEpochMilli(1000),
                repository.findCreationDates(2, List.of("one", "two")).get("one"));
        assertFalse(repository.findCreationDates(2, List.of("one", "two")).containsKey("two"));
    }

    @Test void draftTitlesAndEditorSnapshotsAreReadIndependentlyFromPublishedContent() {
        when(query.into(org.mockito.ArgumentMatchers.<Document>anyList())).thenAnswer(call -> {
            List<Document> result = call.getArgument(0);
            result.add(new Document("_id", "one").append("draft", new Document("name", "Draft")));
            result.add(new Document("_id", "two").append("draft", null));
            result.add(new Document("_id", "three").append("draft", new Document("name", 42)));
            return result;
        });
        assertEquals(Map.of("one", "Draft"),
                repository.findDraftTitles(2, List.of("one", "two")));

        Document editable = new Document("_id", "one").append("draft", new Document("name", "Draft"));
        when(query.first()).thenReturn(editable);
        assertSame(editable, repository.findEditable(2, "one"));
        assertSame(editable, repository.findForChange(2, "one"));
    }

    @Test void emptyDateTitleAndSummaryBatchesSkipMongoQueries() {
        assertTrue(repository.findCreationDates(2, List.of()).isEmpty());
        assertTrue(repository.findDraftTitles(2, List.of()).isEmpty());
        assertTrue(repository.findEditorSummaries(2, List.of()).isEmpty());
        verifyNoInteractions(collection);
    }
    @Test void closesConfiguredClientWithoutOpeningAConnection() {
        LessonMongoRepository configured=new LessonMongoRepository("mongodb://localhost:27017");

        assertDoesNotThrow(configured::close);
    }

    @Test void mongoWriteFailuresBecomeSafeServiceUnavailableErrors() {
        doThrow(new MongoException("private connection detail"))
                .when(collection).insertOne(any(Document.class));
        ResponseStatusException insertFailure = assertThrows(ResponseStatusException.class,
                () -> repository.insertLesson(2, "module", "lesson",
                        Map.of("name", "Lesson"), false, 1));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, insertFailure.getStatusCode());

        when(collection.findOneAndUpdate(any(Bson.class), any(Bson.class), any(
                com.mongodb.client.model.FindOneAndUpdateOptions.class)))
                .thenThrow(new MongoException("private connection detail"));
        ResponseStatusException saveFailure = assertThrows(ResponseStatusException.class,
                () -> repository.saveLesson(2, "lesson", 1,
                        Map.of("name", "Changed"), false, 1));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, saveFailure.getStatusCode());
        assertFalse(saveFailure.getReason().contains("private connection detail"));
    }

    @Test void metadataCasConflictsAndRestoreFailuresAreReportedSafely() {
        when(collection.findOneAndUpdate(any(Bson.class), any(Bson.class), any(
                com.mongodb.client.model.FindOneAndUpdateOptions.class))).thenReturn(null);
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> repository.moveLesson(2, "lesson", 1, "target", 1)).getStatusCode());
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> repository.archiveLesson(2, "lesson", 1, 1)).getStatusCode());

        when(collection.replaceOne(any(Bson.class), any(Document.class)))
                .thenThrow(new MongoException("private connection detail"));
        ResponseStatusException restoreFailure = assertThrows(ResponseStatusException.class,
                () -> repository.restoreAfterSqlFailure(2, "lesson", 2, new Document()));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, restoreFailure.getStatusCode());
        assertFalse(restoreFailure.getReason().contains("private connection detail"));
    }

    @Test void activeModuleContentChecksLessonsAndAssessmentsAndHandlesUnavailableStore() {
        ResponseStatusException unavailable = assertThrows(ResponseStatusException.class,
                () -> repository.hasActiveModuleContent(2, "module"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, unavailable.getStatusCode());

        @SuppressWarnings("unchecked") MongoCollection<Document> assessmentCollection =
                mock(MongoCollection.class);
        @SuppressWarnings("unchecked") FindIterable<Document> assessmentQuery =
                mock(FindIterable.class);
        when(assessmentCollection.find(any(Bson.class))).thenReturn(assessmentQuery);
        when(assessmentQuery.projection(any(Bson.class))).thenReturn(assessmentQuery);
        ReflectionTestUtils.setField(repository, "assessments", assessmentCollection);

        when(query.first()).thenReturn(null);
        when(assessmentQuery.first()).thenReturn(null);
        assertFalse(repository.hasActiveModuleContent(2, "module"));

        when(query.first()).thenReturn(new Document("_id", "lesson"));
        clearInvocations(assessmentCollection);
        assertTrue(repository.hasActiveModuleContent(2, "module"));
        verify(assessmentCollection).find(any(Bson.class));

        when(query.first()).thenReturn(null);
        clearInvocations(assessmentCollection);
        when(assessmentQuery.first()).thenReturn(new Document("_id", "assessment"));
        assertTrue(repository.hasActiveModuleContent(2, "module"));

        when(assessmentQuery.first()).thenThrow(new MongoException("private connection detail"));
        ResponseStatusException failure = assertThrows(ResponseStatusException.class,
                () -> repository.hasActiveModuleContent(2, "module"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, failure.getStatusCode());
        assertFalse(failure.getReason().contains("private connection detail"));
    }

}
