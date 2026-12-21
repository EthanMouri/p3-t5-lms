package com.rev.lms.review.controller;
import com.rev.lms.review.auth.ReviewAccessService;
import com.rev.lms.review.dto.*;
import com.rev.lms.review.model.*;
import com.rev.lms.review.service.ReviewService;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ReviewControllerWorkflowTest {
    private final ReviewService service=mock(ReviewService.class);
    private final ReviewController controller=new ReviewController(service,new ReviewAccessService());
    private JwtAuthenticationToken actor(int id,String role) {
        var jwt=Jwt.withTokenValue("token").header("alg","RS256").subject(""+id).claim("email","user@example.com").build();
        return new JwtAuthenticationToken(jwt,List.of(new SimpleGrantedAuthority("ROLE_"+role)));
    }
    @Test void routesUseAuthenticatedActorAndCoursePath() {
        var student=actor(31,"STUDENT");var admin=actor(1,"ADMIN");var r=new Review();
        when(service.createReview(r)).thenReturn(r);
        assertEquals(201,controller.createReview(r,student).getStatusCode().value());
        assertEquals(31,r.getUserId());
        assertEquals(201,controller.createCourseReview(2,r,student).getStatusCode().value());assertEquals(2,r.getClassId());
        assertEquals(201,controller.createEnrollmentReview("id",r,student).getStatusCode().value());
        verify(service).createEnrollmentReview("id",31,r);
        controller.getReviewsByClassId(2,student);verify(service).getReviewsForClass(2,31,"token");
        controller.getReviewByStudentAndClass(31,2,student);verify(service).getReviewByStudentIdAndClassId(31,2);
        controller.updateReview(31,2,r,student);verify(service).updateReview(31,2,r);
        var update=new ReviewReactionUpdate();update.setReaction("LIKE");update.setPreviousReaction("DISLIKE");
        assertEquals("DISLIKE",update.getPreviousReaction());
        controller.updateReviewReaction(32,2,update,student);verify(service).updateReviewReaction(32,2,31,"LIKE");
        assertEquals(204,controller.deleteReview(31,2,student).getStatusCode().value());verify(service).deleteReview(31,2);
        var average=new ReviewAverageDTO(2,4.5,7);when(service.getAverageRating(2)).thenReturn(average);
        assertSame(average,controller.getAverageRatingLegacy(2));assertSame(average,controller.getAverageRating(2));
        when(service.count()).thenReturn(271L);assertEquals(271,controller.count(admin));
    }
    @Test void moderationSupportsExistingValidRequestForms() {
        var admin=actor(1,"ADMIN");
        controller.moderate(2,31,Map.of("moderationStatus","hidden"),admin);
        controller.moderate(99,null,Map.of("status","visible","userId","31","classId","2"),admin);
        controller.moderateTwoPart(2,31,Map.of("moderationStatus","hidden"),admin);
        controller.moderateTwoPart(2,31,Map.of("status","visible"),admin);
        verify(service,times(2)).moderateReview(2,31,ModerationStatus.HIDDEN);
        verify(service,times(2)).moderateReview(2,31,ModerationStatus.VISIBLE);
    }
}
