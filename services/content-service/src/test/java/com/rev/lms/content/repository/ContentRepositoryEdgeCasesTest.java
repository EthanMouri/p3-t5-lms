package com.rev.lms.content.repository;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ContentRepositoryEdgeCasesTest {
    private final MongoTemplate mongo=mock(MongoTemplate.class);

    @Test void rejectsMissingOrOutOfRangeCourseIdentifiers() {
        var locations=new ContentLocationRepository(mongo);
        for (Object id:new Object[]{null,0,-1,((long)Integer.MAX_VALUE)+1}) {
            when(mongo.findOne(any(Query.class),eq(Document.class),eq("course_modules")))
                    .thenReturn(new Document("class_id",id));
            assertTrue(locations.courseForModule("module").isEmpty());
        }
        when(mongo.findOne(any(Query.class),eq(Document.class),eq("course_modules"))).thenReturn(new Document("class_id",25L));
        assertEquals(25,locations.courseForModule("module").orElseThrow());
    }

    @Test void mismatchedSnapshotFieldsAndAbsentDatesAreNeverReturned() {
        var lessons=new LessonMongoRepository(mongo);
        when(mongo.find(any(Query.class),eq(Document.class),eq("lessons_mongo"))).thenReturn(List.of(
                new Document("_id","absent"),
                new Document("_id","not-string").append("published",new Document("name",25)),
                new Document("_id","blank").append("published",new Document("name"," ")),
                new Document("_id","valid").append("published",new Document("name","Lesson"))));
        assertEquals(Map.of("valid","Lesson"),lessons.findPublishedTitles(25,List.of("absent","not-string","blank","valid")));
        assertTrue(lessons.findCreationDates(25,List.of("absent","valid")).isEmpty());
        assertTrue(lessons.findCreationDates(25,List.of()).isEmpty());

        for (Document snapshot : List.of(new Document(),new Document("name",25),new Document("name"," "))) {
            when(mongo.findOne(any(Query.class),eq(Document.class),eq("lessons_mongo")))
                    .thenReturn(new Document("published",snapshot));
            assertTrue(lessons.findPublished(25,"lesson").isEmpty());
        }
    }

    @Test void ignoresMalformedAndBlankEditorSummaryTitles() {
        var lessons=new LessonMongoRepository(mongo);
        var rows=List.of(new Document("_id","missing-title"),
                new Document("_id","blank").append("title"," "),
                new Document("_id","good").append("title","Draft Lesson").append("status","Draft"));
        when(mongo.aggregate(any(Aggregation.class),eq("lessons_mongo"),eq(Document.class)))
                .thenReturn(new AggregationResults<>(rows,new Document()));
        assertEquals(List.of("good"),List.copyOf(lessons.findEditorSummaries(25,List.of("missing-title","blank","good")).keySet()));
        assertTrue(lessons.findEditorSummaries(25,List.of()).isEmpty());
    }

    @Test void accountsForMissingProjectionAndSameTimestampLifecycleEvents() {
        var courses=new CourseReferenceRepository(mongo);
        when(mongo.findOne(any(Query.class),eq(Document.class),eq("course_references"))).thenReturn(null);
        assertDoesNotThrow(()->courses.lockEditableCourse(25,"PUBLISHED"));
        var at=Instant.parse("2026-01-01T00:00:00Z");
        assertThrows(IllegalStateException.class,()->courses.applyCourseEvent(25,"PUBLISHED",at,"event"));
        when(mongo.findOne(any(Query.class),eq(Document.class),eq("course_references"))).thenReturn(
                new Document("course_status","ARCHIVED").append("last_course_event_at",Date.from(at)));
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,
                ()->courses.lockEditableCourse(25,"PUBLISHED")).getStatusCode());
        courses.applyCourseEvent(25,"PUBLISHED",at,"ignored");
        verify(mongo,never()).updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq("course_references"));
        courses.applyCourseEvent(25,"ARCHIVED",at,"archive");
        verify(mongo).updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq("course_references"));
        when(mongo.findOne(any(Query.class),eq(Document.class),eq("course_references"))).thenReturn(
                new Document("course_status","PUBLISHED").append("last_course_event_at",Date.from(at)));
        courses.applyCourseEvent(25,"ARCHIVED",at,"same-time");
        courses.applyCourseEvent(25,"PUBLISHED",at.plusSeconds(1),"later");
        verify(mongo,times(3)).updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq("course_references"));
    }

    @Test void preservesValidTraceIdAndReplacesMalformedOne() {
        var outbox=new ContentOutboxRepository(mongo,"test-only-outbox");
        String valid="0123456789abcdef0123456789abcdef";
        String previous=MDC.get("traceId");
        try {
            MDC.put("traceId",valid);
            outbox.recordCompletion(25,12,"lesson",1,2,false);
            MDC.put("traceId","invalid");
            outbox.recordCompletion(25,12,"lesson",1,2,false);
        } finally {
            if(previous==null) MDC.remove("traceId"); else MDC.put("traceId",previous);
        }
        ArgumentCaptor<Document> captured=ArgumentCaptor.forClass(Document.class);
        verify(mongo,times(2)).insert(captured.capture(),eq("test-only-outbox"));
        assertEquals(valid,captured.getAllValues().get(0).getString("trace_id"));
        assertTrue(captured.getAllValues().get(1).getString("trace_id").matches("[a-fA-F0-9]{32}"));
        assertNotEquals("invalid",captured.getAllValues().get(1).getString("trace_id"));
    }
}
