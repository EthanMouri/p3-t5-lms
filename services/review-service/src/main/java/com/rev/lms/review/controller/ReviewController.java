package com.rev.lms.review.controller;

import com.rev.lms.review.auth.ReviewAccessService;
import com.rev.lms.review.dto.ReviewAverageDTO;
import com.rev.lms.review.dto.ReviewDTO;
import com.rev.lms.review.dto.ReviewReactionUpdate;
import com.rev.lms.review.model.ModerationStatus;
import com.rev.lms.review.model.Review;
import com.rev.lms.review.service.ReviewService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ReviewController {
    private final ReviewService reviewService;
    private final ReviewAccessService reviewAccessService;

    public ReviewController(ReviewService reviewService, ReviewAccessService reviewAccessService) {
        this.reviewService = reviewService;
        this.reviewAccessService = reviewAccessService;
    }

    @GetMapping({"/api/reviews/{classId}", "/api/v1/courses/{classId}/reviews"})
    public List<ReviewDTO> getReviewsByClassId(@PathVariable Integer classId, Authentication authentication) {
        var actor = reviewAccessService.authenticate(authentication);
        return reviewService.getReviewsForClass(classId, actor.userId(), ((org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken) authentication).getToken().getTokenValue());
    }

    @GetMapping("/api/v1/admin/reviews/count")
    public long count(Authentication authentication) {
        reviewAccessService.requireAdmin(authentication);
        return reviewService.count();
    }

    @GetMapping("/api/reviews/average/{classId}")
    public ReviewAverageDTO getAverageRatingLegacy(@PathVariable Integer classId) {
        return reviewService.getAverageRating(classId);
    }

    @GetMapping("/api/v1/courses/{courseId}/rating")
    public ReviewAverageDTO getAverageRating(@PathVariable Integer courseId) {
        return reviewService.getAverageRating(courseId);
    }

    @GetMapping("/api/reviews/{studentId}/{classId}")
    public Review getReviewByStudentAndClass(@PathVariable Integer studentId,
                                             @PathVariable Integer classId,
                                             Authentication authentication) {
        reviewAccessService.requireOwnerOrAdmin(authentication, studentId);
        return reviewService.getReviewByStudentIdAndClassId(studentId, classId);
    }

    @PostMapping("/api/reviews")
    public ResponseEntity<Review> createReview(@Valid @RequestBody Review review,
                                               Authentication authentication) {
        review.setUserId(reviewAccessService.requireLearner(authentication).userId());
        return ResponseEntity.status(HttpStatus.CREATED).body(reviewService.createReview(review));
    }

    @PostMapping("/api/v1/courses/{courseId}/reviews")
    public ResponseEntity<Review> createCourseReview(@PathVariable Integer courseId,
                                                     @Valid @RequestBody Review review,
                                                     Authentication authentication) {
        review.setUserId(reviewAccessService.requireLearner(authentication).userId());
        review.setClassId(courseId);
        return ResponseEntity.status(HttpStatus.CREATED).body(reviewService.createReview(review));
    }

    @PostMapping("/api/v1/enrollments/{enrollmentId}/reviews")
    public ResponseEntity<Review> createEnrollmentReview(@PathVariable String enrollmentId,
                                                         @Valid @RequestBody Review review,
                                                         Authentication authentication) {
        int actorId = reviewAccessService.requireLearner(authentication).userId();
        return ResponseEntity.status(HttpStatus.CREATED).body(reviewService.createEnrollmentReview(enrollmentId, actorId, review));
    }

    @PutMapping("/api/reviews/{userId}/{classId}")
    public Review updateReview(@PathVariable Integer userId, @PathVariable Integer classId,
                               @Valid @RequestBody Review review,
                               Authentication authentication) {
        reviewAccessService.requireOwnerOrAdmin(authentication, userId);
        return reviewService.updateReview(userId, classId, review);
    }

    @PutMapping("/api/reviews/reaction/{userId}/{classId}")
    public Review updateReviewReaction(@PathVariable Integer userId, @PathVariable Integer classId,
                                       @RequestBody ReviewReactionUpdate update,
                                       Authentication authentication) {
        var actor = reviewAccessService.authenticate(authentication);
        return reviewService.updateReviewReaction(userId, classId, actor.userId(), update.getReaction());
    }

    @PatchMapping("/api/v1/admin/reviews/{classId}/moderation")
    public Review moderate(@PathVariable Integer classId,
                           @RequestParam(required = false) Integer userId,
                           @RequestBody Map<String, String> body,
                           Authentication authentication) {
        reviewAccessService.requireAdmin(authentication);
        String value = body.containsKey("moderationStatus")
                ? body.get("moderationStatus")
                : body.get("status");
        if (userId == null) userId = body.containsKey("userId")
                ? Integer.valueOf(body.get("userId")) : null;
        if (body.containsKey("classId")) classId = Integer.valueOf(body.get("classId"));
        ModerationStatus status = ModerationStatus.valueOf(value.toUpperCase());
        return reviewService.moderateReview(classId, userId, status);
    }

    @PatchMapping("/api/v1/admin/reviews/{classId}/{userId}/moderation")
    public Review moderateTwoPart(@PathVariable Integer classId,
                                  @PathVariable Integer userId,
                                  @RequestBody Map<String, String> body,
                                  Authentication authentication) {
        reviewAccessService.requireAdmin(authentication);
        String value = body.containsKey("moderationStatus")
                ? body.get("moderationStatus")
                : body.get("status");
        ModerationStatus status = ModerationStatus.valueOf(value.toUpperCase());
        return reviewService.moderateReview(classId, userId, status);
    }

    @DeleteMapping("/api/reviews/{userId}/{classId}")
    public ResponseEntity<Void> deleteReview(@PathVariable Integer userId,
                                             @PathVariable Integer classId,
                                             Authentication authentication) {
        reviewAccessService.requireOwnerOrAdmin(authentication, userId);
        reviewService.deleteReview(userId, classId);
        return ResponseEntity.noContent().build();
    }
}
