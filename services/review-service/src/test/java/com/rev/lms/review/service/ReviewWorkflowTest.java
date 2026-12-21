package com.rev.lms.review.service;

import com.rev.lms.review.model.*;
import com.rev.lms.review.repository.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReviewWorkflowTest {
    private final ReviewRepository reviews=mock(ReviewRepository.class);
    private final ReviewEligibilityRepository eligibility=mock(ReviewEligibilityRepository.class);
    private final ReviewOutboxRepository outbox=mock(ReviewOutboxRepository.class);
    private final ReviewReactionRepository reactions=mock(ReviewReactionRepository.class);
    private final ReviewDirectoryClient directory=mock(ReviewDirectoryClient.class);
    private final ReviewService service=new ReviewService(reviews,eligibility,outbox,reactions,directory);
    private static Review review() {
        var r=new Review();r.setUserId(31);r.setClassId(2);r.setRating(5);r.setTeacherScore(4);
        r.setContentScore(3);r.setPacingScore(2);r.setReviewText("Useful examples");return r;
    }
    private static void status(int expected,Runnable call) {
        assertEquals(expected,assertThrows(ResponseStatusException.class,call::run).getStatusCode().value());
    }
    @Test void enrollmentOwnershipAndDuplicateRules() {
        var r=review();
        status(404,()->service.createEnrollmentReview("enrollment-1",31,r));
        when(eligibility.findByEnrollmentId("enrollment-1")).thenReturn(Optional.of(new ReviewEligibility(2,31,LocalDateTime.now())));
        status(403,()->service.createEnrollmentReview("enrollment-1",32,r));
        when(eligibility.existsByClassIdAndUserId(2,31)).thenReturn(true);
        when(reviews.save(any(Review.class))).thenAnswer(i->i.getArgument(0));
        r.setClassId(99);r.setUserId(999);r.setLikes(40);r.setDislikes(20);
        assertSame(r,service.createEnrollmentReview("enrollment-1",31,r));
        assertEquals(31,r.getUserId());assertEquals(2,r.getClassId());assertEquals(0,r.getLikes());assertEquals(0,r.getDislikes());
        assertEquals(LocalDate.now(),r.getCreatedAt());assertNull(r.getModifiedAt());
        verify(outbox).recordReviewCreated(r);
        when(reviews.existsById(new ReviewId(31,2))).thenReturn(true);
        status(409,()->service.createReview(r));
        r.setUserId(null);status(400,()->service.createReview(r));
        r.setUserId(0);status(400,()->service.createReview(r));
        r.setUserId(31);r.setClassId(-1);status(400,()->service.createReview(r));
    }
    @Test void editsPreserveIdentityAndDeletionAndRatingUseVisibleRows() {
        var id=new ReviewId(31,2);var old=review();var changed=review();changed.setRating(2);changed.setTeacherScore(5);
        changed.setContentScore(4);changed.setPacingScore(3);changed.setReviewText("Updated");old.setLikes(12);
        assertNull(service.getReviewByStudentIdAndClassId(31,2));
        status(404,()->service.updateReview(31,2,changed));
        status(404,()->service.moderateReview(2,31,ModerationStatus.HIDDEN));
        status(404,()->service.deleteReview(31,2));
        when(reviews.findById(id)).thenReturn(Optional.of(old));
        when(reviews.lockReview(31,2)).thenReturn(Optional.of(old));
        when(reviews.save(old)).thenReturn(old);when(reviews.existsById(id)).thenReturn(true);
        assertSame(old,service.getReviewByStudentIdAndClassId(31,2));
        var updated=service.updateReview(31,2,changed);
        assertEquals(2,updated.getRating());assertEquals(5,updated.getTeacherScore());assertEquals(4,updated.getContentScore());
        assertEquals(3,updated.getPacingScore());assertEquals("Updated",updated.getReviewText());
        assertEquals(0,updated.getLikes());assertEquals(0,updated.getDislikes());verify(reactions).clear(31,2);assertEquals(LocalDate.now(),updated.getModifiedAt());
        assertEquals(ModerationStatus.HIDDEN,service.moderateReview(2,31,ModerationStatus.HIDDEN).getModerationStatus());
        service.deleteReview(31,2);verify(reviews).deleteById(id);
        assertEquals(0,service.getAverageRating(2).getAverage());
        when(reviews.averageRatingByClassId(2,ModerationStatus.VISIBLE)).thenReturn(4.36);
        when(reviews.countByClassId(2,ModerationStatus.VISIBLE)).thenReturn(7L);
        var rating=service.getAverageRating(2);assertEquals(4.4,rating.getAverage());assertEquals(7,rating.getCount());assertEquals(2,rating.getClassId());
        when(reviews.count()).thenReturn(271L);assertEquals(271,service.count());
    }
    @Test void directoryFailuresAreNotEmptyReviewsAndMissingNamesHaveFallbacks() {
        assertTrue(service.getReviewsForClass(2,32,"token").isEmpty());verifyNoInteractions(directory);
        when(reviews.findByClassId(2)).thenReturn(List.of(review()));
        when(directory.course(2,"token")).thenReturn(new ReviewDirectoryClient.CourseInfo(2,"Java",11,"Teacher"));
        when(directory.names(Set.of(11,31),"token")).thenReturn(Map.of());
        var dto=service.getReviewsForClass(2,32,"token").getFirst();
        assertEquals("User #31",dto.getReviewerName());assertEquals("Teacher",dto.getInstructorName());
        assertEquals(5,dto.getRating());assertEquals(4,dto.getTeacherScore());assertEquals(3,dto.getContentScore());assertEquals(2,dto.getPacingScore());
        for(var code:List.of(HttpStatus.FORBIDDEN,HttpStatus.NOT_FOUND,HttpStatus.INTERNAL_SERVER_ERROR)) {
            doThrow(responseException(code)).when(directory).course(2,"token");
            status(code==HttpStatus.INTERNAL_SERVER_ERROR?503:code.value(),()->service.getReviewsForClass(2,32,"token"));
        }
        doThrow(new RestClientException("offline")).when(directory).course(2,"token");
        status(503,()->service.getReviewsForClass(2,32,"token"));
    }
    private static RestClientResponseException responseException(HttpStatus code) {
        if (code.is5xxServerError()) return HttpServerErrorException.create(code,"error",new org.springframework.http.HttpHeaders(),new byte[0],java.nio.charset.StandardCharsets.UTF_8);
        return HttpClientErrorException.create(code,"error",new org.springframework.http.HttpHeaders(),new byte[0],java.nio.charset.StandardCharsets.UTF_8);
    }
    @Test void rejectsUnbalancedReactionCounts() {
        status(404,()->service.updateReviewReaction(31,2,32,"LIKE"));
        var r=review();when(reviews.lockReview(31,2)).thenReturn(Optional.of(r));
        when(reactions.find(31,2,32)).thenReturn("LIKE");
        status(409,()->service.updateReviewReaction(31,2,32,null));
        r.setLikes(0);when(reactions.find(31,2,32)).thenReturn("DISLIKE");
        status(409,()->service.updateReviewReaction(31,2,32,null));
    }
}
