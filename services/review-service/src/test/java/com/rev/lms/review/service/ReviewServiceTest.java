package com.rev.lms.review.service;

import com.rev.lms.review.model.Review;
import com.rev.lms.review.model.ReviewId;
import com.rev.lms.review.repository.ReviewEligibilityRepository;
import com.rev.lms.review.repository.ReviewOutboxRepository;
import com.rev.lms.review.repository.ReviewRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReviewServiceTest {
    private final ReviewRepository reviews = mock(ReviewRepository.class);
    private final ReviewEligibilityRepository eligibility = mock(ReviewEligibilityRepository.class);
    private final ReviewOutboxRepository outbox = mock(ReviewOutboxRepository.class);
    private final ReviewService service = new ReviewService(reviews, eligibility, outbox,
            mock(com.rev.lms.review.repository.ReviewReactionRepository.class), mock(ReviewDirectoryClient.class));

    @Test
    void requiresEnrollmentBeforeCreatingReview() {
        Review review = review(10, 20);
        when(eligibility.existsByClassIdAndUserId(20, 10)).thenReturn(false);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.createReview(review));

        assertEquals(403, error.getStatusCode().value());
    }

    @Test
    void createsReviewForEnrolledUserAndRecordsOutbox() {
        Review review = review(10, 20);
        Review saved = review(10, 20);
        when(eligibility.existsByClassIdAndUserId(20, 10)).thenReturn(true);
        when(reviews.existsById(new ReviewId(10, 20))).thenReturn(false);
        when(reviews.save(any(Review.class))).thenReturn(saved);

        service.createReview(review);

        verify(outbox).recordReviewCreated(saved);
    }

    private static Review review(int userId, int classId) {
        Review review = new Review();
        review.setUserId(userId);
        review.setClassId(classId);
        review.setRating(5);
        review.setTeacherScore(5);
        review.setContentScore(5);
        review.setPacingScore(5);
        return review;
    }
}
