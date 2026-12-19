package com.rev.lms.review.service;

import com.rev.lms.review.dto.ReviewAverageDTO;
import com.rev.lms.review.dto.ReviewDTO;
import com.rev.lms.review.model.ModerationStatus;
import com.rev.lms.review.model.Review;
import com.rev.lms.review.model.ReviewId;
import com.rev.lms.review.repository.ReviewEligibilityRepository;
import com.rev.lms.review.repository.ReviewOutboxRepository;
import com.rev.lms.review.repository.ReviewRepository;
import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReviewService {
    private final ReviewRepository reviewRepository;
    private final ReviewEligibilityRepository eligibilityRepository;
    private final ReviewOutboxRepository outboxRepository;

    public ReviewService(ReviewRepository reviewRepository,
                         ReviewEligibilityRepository eligibilityRepository,
                         ReviewOutboxRepository outboxRepository) {
        this.reviewRepository = reviewRepository;
        this.eligibilityRepository = eligibilityRepository;
        this.outboxRepository = outboxRepository;
    }

    public List<ReviewDTO> getReviewsForClass(Integer classId) {
        return reviewRepository.findByClassId(classId).stream()
                .map(this::toDto)
                .toList();
    }

    public Review getReviewByStudentIdAndClassId(Integer studentId, Integer classId) {
        return reviewRepository.findById(new ReviewId(studentId, classId)).orElse(null);
    }

    @Transactional
    public Review createReview(Review review) {
        positiveId(review.getUserId(), "userId");
        positiveId(review.getClassId(), "classId");
        if (!eligibilityRepository.existsByClassIdAndUserId(review.getClassId(), review.getUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "User is not enrolled in this course");
        }
        ReviewId id = new ReviewId(review.getUserId(), review.getClassId());
        if (reviewRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Review already exists for this user and class");
        }
        review.setLikes(0);
        review.setDislikes(0);
        review.setCreatedAt(LocalDate.now());
        review.setModifiedAt(null);
        review.setModerationStatus(ModerationStatus.VISIBLE);
        Review saved = reviewRepository.save(review);
        outboxRepository.recordReviewCreated(saved);
        return saved;
    }

    @Transactional
    public Review updateReview(Integer userId, Integer classId, Review review) {
        Review existing = reviewRepository.findById(new ReviewId(userId, classId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));
        existing.setRating(review.getRating());
        existing.setTeacherScore(review.getTeacherScore());
        existing.setContentScore(review.getContentScore());
        existing.setPacingScore(review.getPacingScore());
        existing.setReviewText(review.getReviewText());
        existing.setModifiedAt(LocalDate.now());
        return reviewRepository.save(existing);
    }

    @Transactional
    public Review updateReviewReaction(Integer userId, Integer classId,
                                       String previousReaction, String reaction) {
        if (!isValidReaction(previousReaction) || !isValidReaction(reaction)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Reaction must be LIKE, DISLIKE, or null");
        }
        Review existing = reviewRepository.findById(new ReviewId(userId, classId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));
        if ("LIKE".equals(previousReaction)) existing.setLikes(existing.getLikes() - 1);
        if ("DISLIKE".equals(previousReaction)) existing.setDislikes(existing.getDislikes() - 1);
        if ("LIKE".equals(reaction)) existing.setLikes(existing.getLikes() + 1);
        if ("DISLIKE".equals(reaction)) existing.setDislikes(existing.getDislikes() + 1);
        if (existing.getLikes() < 0 || existing.getDislikes() < 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Review reaction counts are inconsistent");
        }
        return reviewRepository.save(existing);
    }

    @Transactional
    public Review moderateReview(Integer classId, Integer userId, ModerationStatus status) {
        Review review = reviewRepository.findById(new ReviewId(userId, classId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));
        review.setModerationStatus(status);
        return reviewRepository.save(review);
    }

    @Transactional
    public void deleteReview(Integer userId, Integer classId) {
        ReviewId id = new ReviewId(userId, classId);
        if (!reviewRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found");
        }
        reviewRepository.deleteById(id);
    }

    public ReviewAverageDTO getAverageRating(Integer classId) {
        Double average = reviewRepository.averageRatingByClassId(classId, ModerationStatus.VISIBLE);
        long count = reviewRepository.countByClassId(classId, ModerationStatus.VISIBLE);
        double rounded = average == null ? 0.0 : Math.round(average * 10.0) / 10.0;
        return new ReviewAverageDTO(classId, rounded, count);
    }

    private ReviewDTO toDto(Review review) {
        return new ReviewDTO(
                review.getUserId(), review.getClassId(), null, null,
                review.getRating(), review.getTeacherScore(), review.getContentScore(),
                review.getPacingScore(), review.getReviewText(), review.getLikes(),
                review.getDislikes(), null, review.getCreatedAt(),
                review.getModifiedAt(), null);
    }

    private boolean isValidReaction(String reaction) {
        return reaction == null || "LIKE".equals(reaction) || "DISLIKE".equals(reaction);
    }

    private void positiveId(Integer id, String name) {
        if (id == null || id < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, name + " must be positive");
        }
    }
}
