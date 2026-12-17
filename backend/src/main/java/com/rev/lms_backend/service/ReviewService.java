
package com.rev.lms_backend.service;

import com.rev.lms_backend.model.*;
import com.rev.lms_backend.repository.*;
import org.springframework.stereotype.Service;
import com.rev.lms_backend.dto.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final ClassRepository classRepository;
    private final UsersRepository usersRepository;

    public ReviewService(
            ReviewRepository reviewRepository,
            ClassRepository classRepository,
            UsersRepository usersRepository
    ) {
        this.reviewRepository = reviewRepository;
        this.classRepository = classRepository;
        this.usersRepository = usersRepository;
    }

    public List<ReviewDTO> getReviewsForClass(Integer classId) {

        List<Review> reviews =
                reviewRepository.findByClassId(classId);

        return reviews.stream()
            .map(review -> {

                ClassModel clazz =
                        classRepository.getReferenceById(review.getClassId());

                Users student =
                        usersRepository.getReferenceById(review.getUserId());

                Users teacher =
                        usersRepository.getReferenceById(clazz.getTeacherId());

                String studentName =
                        student.getFirstName() + " " + student.getLastName();

                String teacherName =
                        teacher.getFirstName() + " " + teacher.getLastName();

                return new ReviewDTO(
                    review.getUserId(),
                    review.getClassId(),
                    clazz.getClassName(),
                    teacherName,
                    review.getRating(),
                    review.getTeacherScore(),
                    review.getContentScore(),
                    review.getPacingScore(),
                    review.getReviewText(),
                    review.getLikes(),
                    review.getDislikes(),
                    studentName,
                    review.getCreatedAt(),
                    review.getModifiedAt(),
                    null
                );
            })
            .toList();
    }

    public Review getReviewByStudentIdAndClassId(
            Integer studentId,
            Integer classId
    ) {
        ReviewId reviewId = new ReviewId(studentId, classId);

        return reviewRepository.findById(reviewId).orElse(null);
    }

    public Review createReview(Review review) {

        if (!classRepository.existsById(review.getClassId())) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Class not found"
            );
        }

        if (!usersRepository.existsById(review.getUserId())) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "User not found"
            );
        }

        ReviewId reviewId =
                new ReviewId(review.getUserId(), review.getClassId());

        if (reviewRepository.existsById(reviewId)) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Review already exists for this user and class"
            );
        }

        review.setLikes(0);
        review.setDislikes(0);
        review.setCreatedAt(LocalDate.now());
        review.setModifiedAt(null);

        return reviewRepository.save(review);
    }

    public Review updateReview(
            Integer userId,
            Integer classId,
            Review review
    ) {
        ReviewId reviewId = new ReviewId(userId, classId);

        Review existingReview = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Review not found"
                ));

        existingReview.setRating(review.getRating());
        existingReview.setTeacherScore(review.getTeacherScore());
        existingReview.setContentScore(review.getContentScore());
        existingReview.setPacingScore(review.getPacingScore());
        existingReview.setReviewText(review.getReviewText());
        existingReview.setModifiedAt(LocalDate.now());
        existingReview.setLikes(0);
        existingReview.setDislikes(0);

        return reviewRepository.save(existingReview);
    }

    public Review updateReviewReaction(
            Integer userId,
            Integer classId,
            String previousReaction,
            String reaction) {
        if (!isValidReaction(previousReaction) || !isValidReaction(reaction)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reaction must be LIKE, DISLIKE, or null");
        }

        ReviewId reviewId = new ReviewId(userId, classId);
        Review existingReview = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));

        if ("LIKE".equals(previousReaction)) {
            existingReview.setLikes(existingReview.getLikes() - 1);
        } else if ("DISLIKE".equals(previousReaction)) {
            existingReview.setDislikes(existingReview.getDislikes() - 1);
        }

        if ("LIKE".equals(reaction)) {
            existingReview.setLikes(existingReview.getLikes() + 1);
        } else if ("DISLIKE".equals(reaction)) {
            existingReview.setDislikes(existingReview.getDislikes() + 1);
        }

        if (existingReview.getLikes() < 0 || existingReview.getDislikes() < 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Review reaction counts are inconsistent");
        }

        return reviewRepository.save(existingReview);
    }

    private boolean isValidReaction(String reaction) {
        return reaction == null || "LIKE".equals(reaction) || "DISLIKE".equals(reaction);
    }

    /**
     * Average overall rating for a single class (subscores ignored), rounded to
     * one decimal, plus the review count. Returns 0.0 / 0 when there are none.
     */
    public ReviewAverageDTO getAverageRating(Integer classId) {
        Double average = reviewRepository.averageRatingByClassId(classId);
        long count = reviewRepository.countByClassId(classId);
        double rounded = average == null ? 0.0 : Math.round(average * 10.0) / 10.0;
        return new ReviewAverageDTO(classId, rounded, count);
    }

    public void deleteReview(Integer id) {
        // TODO
    }
}
