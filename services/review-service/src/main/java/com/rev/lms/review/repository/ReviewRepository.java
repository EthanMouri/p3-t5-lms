package com.rev.lms.review.repository;

import com.rev.lms.review.model.Review;
import com.rev.lms.review.model.ModerationStatus;
import com.rev.lms.review.model.ReviewId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, ReviewId> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Review r WHERE r.userId=:userId AND r.classId=:classId")
    java.util.Optional<Review> lockReview(@Param("userId") Integer userId, @Param("classId") Integer classId);

    @Query("""
        SELECT r
        FROM Review r
        WHERE r.classId = :classId
          AND r.moderationStatus = com.rev.lms.review.model.ModerationStatus.VISIBLE
    """)
    List<Review> findByClassId(@Param("classId") Integer classId);

    @Query("""
        SELECT AVG(r.rating)
        FROM Review r
        WHERE r.classId = :classId
          AND r.moderationStatus = :status
    """)
    Double averageRatingByClassId(@Param("classId") Integer classId,
                                  @Param("status") ModerationStatus status);

    @Query("""
        SELECT COUNT(r)
        FROM Review r
        WHERE r.classId = :classId
          AND r.moderationStatus = :status
    """)
    long countByClassId(@Param("classId") Integer classId,
                        @Param("status") ModerationStatus status);
}
