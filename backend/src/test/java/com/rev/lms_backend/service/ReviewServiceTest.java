package com.rev.lms_backend.service;

import com.rev.lms_backend.model.Review;
import com.rev.lms_backend.model.ReviewId;
import com.rev.lms_backend.model.ClassModel;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.dto.ReviewDTO;
import com.rev.lms_backend.dto.ReviewAverageDTO;
import com.rev.lms_backend.repository.ClassRepository;
import com.rev.lms_backend.repository.ReviewRepository;
import com.rev.lms_backend.repository.UsersRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

class ReviewServiceTest {

    private ReviewRepository reviewRepository;
    private ClassRepository classRepository;
    private UsersRepository usersRepository;
    private ReviewService reviewService;

    @BeforeEach
    void setUp() {
        reviewRepository = mock(ReviewRepository.class);
        classRepository = mock(ClassRepository.class);
        usersRepository = mock(UsersRepository.class);
        reviewService = new ReviewService(reviewRepository, classRepository, usersRepository);
    }

    @Test
    void createReviewSavesReviewWithServerManagedFields() {
        Review review = new Review();
        review.setUserId(7);
        review.setClassId(12);
        review.setRating(4);
        review.setTeacherScore(5);
        review.setContentScore(4);
        review.setPacingScore(3);
        review.setLikes(10);
        review.setDislikes(2);
        review.setCreatedAt(LocalDate.of(2020, 1, 1));
        review.setModifiedAt(LocalDate.of(2020, 1, 2));

        when(classRepository.existsById(12)).thenReturn(true);
        when(usersRepository.existsById(7)).thenReturn(true);
        when(reviewRepository.save(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Review createdReview = reviewService.createReview(review);

        assertEquals(0, createdReview.getLikes());
        assertEquals(0, createdReview.getDislikes());
        assertEquals(LocalDate.now(), createdReview.getCreatedAt());
        assertNull(createdReview.getModifiedAt());
        verify(reviewRepository).save(review);
    }

    @Test
    void createReviewRejectsAnExistingUserClassReview() {
        Review review = new Review();
        review.setUserId(7);
        review.setClassId(12);

        when(classRepository.existsById(12)).thenReturn(true);
        when(usersRepository.existsById(7)).thenReturn(true);
        when(reviewRepository.existsById(new ReviewId(7, 12))).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reviewService.createReview(review));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(reviewRepository, never()).save(any(Review.class));
    }

    @Test
    void createReviewRejectsMissingClassAndMissingUserBeforeCheckingDuplicates() {
        Review review = new Review();
        review.setUserId(7);
        review.setClassId(12);

        when(classRepository.existsById(12)).thenReturn(false);
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(
                ResponseStatusException.class, () -> reviewService.createReview(review))
                .getStatusCode());

        when(classRepository.existsById(12)).thenReturn(true);
        when(usersRepository.existsById(7)).thenReturn(false);
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(
                ResponseStatusException.class, () -> reviewService.createReview(review))
                .getStatusCode());
        verify(reviewRepository, never()).existsById(any(ReviewId.class));
    }

    @Test
    void classReviewListingJoinsStudentAndTeacherDisplayNames() {
        Review review = new Review();
        review.setUserId(7);
        review.setClassId(12);
        review.setRating(4);
        review.setTeacherScore(5);
        review.setContentScore(3);
        review.setPacingScore(4);
        review.setReviewText("Helpful course");
        review.setLikes(2);
        review.setDislikes(1);
        review.setCreatedAt(LocalDate.of(2026, 1, 2));
        ClassModel clazz = new ClassModel();
        clazz.setClassName("Biology");
        clazz.setTeacherId(9);
        Users student = new Users();
        student.setFirstName("Ada");
        student.setLastName("Lovelace");
        Users teacher = new Users();
        teacher.setFirstName("Grace");
        teacher.setLastName("Hopper");
        when(reviewRepository.findByClassId(12)).thenReturn(java.util.List.of(review));
        when(classRepository.getReferenceById(12)).thenReturn(clazz);
        when(usersRepository.getReferenceById(7)).thenReturn(student);
        when(usersRepository.getReferenceById(9)).thenReturn(teacher);

        ReviewDTO result = reviewService.getReviewsForClass(12).getFirst();

        assertEquals("Biology", result.getClassName());
        assertEquals("Ada Lovelace", result.getReviewerName());
        assertEquals("Grace Hopper", result.getInstructorName());
        assertEquals("Helpful course", result.getReviewText());
        assertNull(result.getUserReaction());
    }

    @Test
    void getReviewByStudentIdAndClassIdReturnsMatchingReview() {
        Review review = new Review();
        review.setUserId(7);
        review.setClassId(12);
        when(reviewRepository.findById(new ReviewId(7, 12)))
                .thenReturn(java.util.Optional.of(review));

        Review result = reviewService.getReviewByStudentIdAndClassId(7, 12);

        assertEquals(review, result);
    }

    @Test
    void getReviewByStudentIdAndClassIdReturnsNullWhenMissing() {
        when(reviewRepository.findById(new ReviewId(7, 12)))
                .thenReturn(java.util.Optional.empty());

        Review result = reviewService.getReviewByStudentIdAndClassId(7, 12);

        assertNull(result);
    }

    @Test
    void updateReviewUpdatesReviewFieldsAndModifiedDate() {
        LocalDate createdAt = LocalDate.of(2020, 1, 1);
        Review existingReview = new Review();
        existingReview.setUserId(7);
        existingReview.setClassId(12);
        existingReview.setRating(2);
        existingReview.setTeacherScore(2);
        existingReview.setContentScore(2);
        existingReview.setPacingScore(2);
        existingReview.setReviewText("Old review");
        existingReview.setLikes(4);
        existingReview.setDislikes(1);
        existingReview.setCreatedAt(createdAt);

        Review changes = new Review();
        changes.setRating(5);
        changes.setTeacherScore(4);
        changes.setContentScore(5);
        changes.setPacingScore(3);
        changes.setReviewText("Updated review");

        when(reviewRepository.findById(new ReviewId(7, 12))).thenReturn(java.util.Optional.of(existingReview));
        when(reviewRepository.save(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Review updatedReview = reviewService.updateReview(7, 12, changes);

        assertEquals(7, updatedReview.getUserId());
        assertEquals(12, updatedReview.getClassId());
        assertEquals(5, updatedReview.getRating());
        assertEquals(4, updatedReview.getTeacherScore());
        assertEquals(5, updatedReview.getContentScore());
        assertEquals(3, updatedReview.getPacingScore());
        assertEquals("Updated review", updatedReview.getReviewText());
        // Editing the review resets reactions to its previous content.
        assertEquals(0, updatedReview.getLikes());
        assertEquals(0, updatedReview.getDislikes());
        assertEquals(createdAt, updatedReview.getCreatedAt());
        assertEquals(LocalDate.now(), updatedReview.getModifiedAt());
    }

    @Test
    void updateReviewReturnsNotFoundWhenReviewDoesNotExist() {
        when(reviewRepository.findById(new ReviewId(7, 12))).thenReturn(java.util.Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reviewService.updateReview(7, 12, new Review()));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(reviewRepository, never()).save(any(Review.class));
    }

    @Test
    void updateReviewReactionSwitchesFromLikeToDislike() {
        Review existingReview = new Review();
        existingReview.setUserId(7);
        existingReview.setClassId(12);
        existingReview.setLikes(4);
        existingReview.setDislikes(1);
        when(reviewRepository.findById(new ReviewId(7, 12)))
                .thenReturn(java.util.Optional.of(existingReview));
        when(reviewRepository.save(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Review updatedReview = reviewService.updateReviewReaction(7, 12, "LIKE", "DISLIKE");

        assertEquals(3, updatedReview.getLikes());
        assertEquals(2, updatedReview.getDislikes());
        verify(reviewRepository).save(existingReview);
    }

    @Test
    void updateReviewReactionHandlesDislikeRemovalAndLikeAddition() {
        Review existingReview = new Review();
        existingReview.setLikes(0);
        existingReview.setDislikes(2);
        when(reviewRepository.findById(new ReviewId(7, 12)))
                .thenReturn(java.util.Optional.of(existingReview));
        when(reviewRepository.save(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Review updated = reviewService.updateReviewReaction(7, 12, "DISLIKE", null);

        assertEquals(0, updated.getLikes());
        assertEquals(1, updated.getDislikes());
        when(reviewRepository.findById(new ReviewId(7, 12)))
                .thenReturn(java.util.Optional.of(updated));
        updated = reviewService.updateReviewReaction(7, 12, null, "LIKE");
        assertEquals(1, updated.getLikes());
        assertEquals(1, updated.getDislikes());
    }

    @Test
    void updateReviewReactionRejectsAnUnmatchedPreviousReaction() {
        Review existingReview = new Review();
        existingReview.setUserId(7);
        existingReview.setClassId(12);
        existingReview.setLikes(0);
        existingReview.setDislikes(0);
        when(reviewRepository.findById(new ReviewId(7, 12)))
                .thenReturn(java.util.Optional.of(existingReview));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reviewService.updateReviewReaction(7, 12, "LIKE", null));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(reviewRepository, never()).save(any(Review.class));
    }

    @Test
    void updateReviewReactionRejectsInvalidReactionValues() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reviewService.updateReviewReaction(7, 12, null, "HEART"));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(reviewRepository, never()).findById(any(ReviewId.class));
    }

    @Test
    void updateReviewReactionRejectsInvalidPreviousReaction() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reviewService.updateReviewReaction(7, 12, "HEART", null));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(reviewRepository, never()).findById(any(ReviewId.class));
    }

    @Test
    void averageRatingRoundsToOneDecimalAndDefaultsWhenNoReviewsExist() {
        when(reviewRepository.averageRatingByClassId(12)).thenReturn(4.26);
        when(reviewRepository.countByClassId(12)).thenReturn(3L);
        ReviewAverageDTO populated = reviewService.getAverageRating(12);
        assertEquals(4.3, populated.getAverage());
        assertEquals(3L, populated.getCount());

        when(reviewRepository.averageRatingByClassId(13)).thenReturn(null);
        when(reviewRepository.countByClassId(13)).thenReturn(0L);
        ReviewAverageDTO empty = reviewService.getAverageRating(13);
        assertEquals(0.0, empty.getAverage());
        assertEquals(0L, empty.getCount());
    }
}
