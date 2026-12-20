package com.rev.lms.review.repository;

import com.rev.lms.review.model.ReviewEligibility;
import com.rev.lms.review.model.ReviewEligibilityId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewEligibilityRepository
        extends JpaRepository<ReviewEligibility, ReviewEligibilityId> {
    boolean existsByClassIdAndUserId(Integer classId, Integer userId);
    java.util.Optional<ReviewEligibility> findByEnrollmentId(String enrollmentId);
}
