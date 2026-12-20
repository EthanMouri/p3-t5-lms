package com.rev.lms.review.service;
import com.rev.lms.review.model.*;
import com.rev.lms.review.repository.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReviewReactionTest {
    private final ReviewRepository reviews=mock(ReviewRepository.class);
    private final ReviewReactionRepository reactions=mock(ReviewReactionRepository.class);
    private final ReviewDirectoryClient directory=mock(ReviewDirectoryClient.class);
    private final ReviewService service=new ReviewService(reviews,mock(ReviewEligibilityRepository.class),
            mock(ReviewOutboxRepository.class),reactions,directory);
    @Test void viewerCanReactToAnotherReviewAndRetryDoesNotInflateCounts() {
        Review review=new Review(); review.setUserId(31);review.setClassId(2);review.setLikes(9);review.setDislikes(2);
        when(reviews.lockReview(31,2)).thenReturn(Optional.of(review));
        when(reviews.save(review)).thenReturn(review);
        var result=service.updateReviewReaction(31,2,32,"LIKE");
        assertEquals(10,result.getLikes());verify(reactions).set(31,2,32,"LIKE");
        when(reactions.find(31,2,32)).thenReturn("LIKE");
        assertEquals(10,service.updateReviewReaction(31,2,32,"LIKE").getLikes());
        result=service.updateReviewReaction(31,2,32,"DISLIKE");
        assertEquals(9,result.getLikes());assertEquals(3,result.getDislikes());
        when(reactions.find(31,2,32)).thenReturn("DISLIKE");
        assertEquals(2,service.updateReviewReaction(31,2,32,null).getDislikes());
        verify(reactions).set(31,2,32,null);
        assertEquals(400,assertThrows(ResponseStatusException.class,()->service.updateReviewReaction(31,2,32,"BAD")).getStatusCode().value());
        review.setModerationStatus(ModerationStatus.HIDDEN);
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.updateReviewReaction(31,2,32,"LIKE")).getStatusCode().value());
    }
    @Test void includesRealNamesAndCurrentViewerReaction() {
        Review review=new Review();review.setUserId(31);review.setClassId(2);
        when(reviews.findByClassId(2)).thenReturn(List.of(review));
        when(directory.course(2,"token")).thenReturn(new ReviewDirectoryClient.CourseInfo(2,"Java",11,"Teacher"));
        when(directory.names(Set.of(11,31),"token")).thenReturn(Map.of(11,"Mira Park",31,"Mira Clarke"));
        when(reactions.find(31,2,32)).thenReturn("DISLIKE");
        var result=service.getReviewsForClass(2,32,"token").getFirst();
        assertEquals("Java",result.getClassName());assertEquals("Mira Park",result.getInstructorName());
        assertEquals("Mira Clarke",result.getReviewerName());assertEquals("DISLIKE",result.getUserReaction());
    }
}
