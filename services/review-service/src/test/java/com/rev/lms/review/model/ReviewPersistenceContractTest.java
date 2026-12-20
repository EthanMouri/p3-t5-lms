package com.rev.lms.review.model;
import com.rev.lms.review.dto.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
class ReviewPersistenceContractTest {
    @Test void compositeKeysDistinguishEachField() {
        for(var keys:List.of(
            List.of(new ReviewId(31,2),new ReviewId(31,2),new ReviewId(32,2),new ReviewId(31,3)),
            List.of(new ReviewEligibilityId(2,31),new ReviewEligibilityId(2,31),new ReviewEligibilityId(3,31),new ReviewEligibilityId(2,32)),
            List.of(new ProcessedEventId("event","consumer"),new ProcessedEventId("event","consumer"),new ProcessedEventId("other","consumer"),new ProcessedEventId("event","other")))) {
            var id=keys.get(0);assertTrue(id.equals(id));assertEquals(id,keys.get(1));assertEquals(id.hashCode(),keys.get(1).hashCode());
            assertNotEquals(id,keys.get(2));assertNotEquals(id,keys.get(3));assertNotEquals(id,"other");assertNotEquals(id,null);
        }
        var id=new ReviewId();id.setUserId(31);id.setClassId(2);assertEquals(31,id.getUserId());assertEquals(2,id.getClassId());
        assertEquals(new ReviewId(31,2),id);
        assertEquals(new ReviewEligibilityId(),new ReviewEligibilityId());
        assertEquals(new ProcessedEventId(),new ProcessedEventId());
        var eligibility=new ReviewEligibility();eligibility.setClassId(2);eligibility.setUserId(31);eligibility.setCompletedAt(LocalDateTime.of(2026,1,1,0,0));
        assertEquals(LocalDateTime.of(2026,1,1,0,0),eligibility.getCompletedAt());
        var event=new ProcessedEvent("event","consumer");assertEquals("event",event.getEventId());assertEquals("consumer",event.getConsumerName());assertNotNull(event.getProcessedAt());
    }
    @Test void persistenceLifecycleAndApiJsonRoundTrip() {
        var review=new Review();review.onCreate();assertEquals(LocalDate.now(),review.getCreatedAt());
        review.setCreatedAt(LocalDate.of(2025,1,1));review.onCreate();assertEquals(LocalDate.of(2025,1,1),review.getCreatedAt());
        review.onUpdate();assertEquals(LocalDate.now(),review.getModifiedAt());
        var mapper=new ObjectMapper();
        var dto=new ReviewDTO(31,2,"Java","Teacher",5,4,3,2,"Good",8,1,"Alice",LocalDate.of(2025,1,1),LocalDate.of(2025,2,1),"LIKE");
        String json=mapper.writeValueAsString(dto);
        var decoded=mapper.readValue(json,ReviewDTO.class);
        assertEquals(mapper.readTree(json),mapper.readTree(mapper.writeValueAsString(decoded)));
        assertEquals("Alice",decoded.getReviewerName());assertEquals(31,decoded.getUserId());assertEquals("LIKE",decoded.getUserReaction());
        var average=mapper.readValue(mapper.writeValueAsString(new ReviewAverageDTO(2,4.3,7)),ReviewAverageDTO.class);
        assertEquals(2,average.getClassId());assertEquals(4.3,average.getAverage());assertEquals(7,average.getCount());
    }
    @Test void reviewResponseBeanPreservesEveryFrontendField() {
        var response = new ReviewDTO();
        var created = LocalDate.of(2026, 1, 1);
        var updated = LocalDate.of(2026, 1, 2);
        response.setUserId(31);
        response.setClassId(2);
        response.setClassName("Java");
        response.setInstructorName("Mira Park");
        response.setRating(5);
        response.setTeacherScore(4);
        response.setContentScore(3);
        response.setPacingScore(2);
        response.setReviewText("Useful practice");
        response.setLikes(8);
        response.setDislikes(1);
        response.setReviewerName("Mira Clarke");
        response.setCreatedAt(created);
        response.setModifiedAt(updated);
        response.setUserReaction("LIKE");
        assertEquals(31,response.getUserId());
        assertEquals(2,response.getClassId());
        assertEquals("Java",response.getClassName());
        assertEquals("Mira Park",response.getInstructorName());
        assertEquals(5,response.getRating());
        assertEquals(4,response.getTeacherScore());
        assertEquals(3,response.getContentScore());
        assertEquals(2,response.getPacingScore());
        assertEquals("Useful practice",response.getReviewText());
        assertEquals(8,response.getLikes());
        assertEquals(1,response.getDislikes());
        assertEquals("Mira Clarke",response.getReviewerName());
        assertEquals(created,response.getCreatedAt());
        assertEquals(updated,response.getModifiedAt());
        assertEquals("LIKE",response.getUserReaction());
        var mapper = new ObjectMapper();
        var expected = new ReviewDTO(31,2,"Java","Mira Park",5,4,3,2,"Useful practice",8,1,"Mira Clarke",created,updated,"LIKE");
        assertEquals(mapper.readTree(mapper.writeValueAsString(expected)),mapper.readTree(mapper.writeValueAsString(response)));

        var average = new ReviewAverageDTO();
        average.setClassId(2);
        average.setAverage(4.3);
        average.setCount(7);
        assertEquals(2,average.getClassId());
        assertEquals(4.3,average.getAverage());
        assertEquals(7,average.getCount());
        assertEquals(mapper.readTree(mapper.writeValueAsString(new ReviewAverageDTO(2,4.3,7))),mapper.readTree(mapper.writeValueAsString(average)));
    }
}
