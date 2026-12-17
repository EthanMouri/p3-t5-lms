package com.rev.lms_backend.repository;

import com.rev.lms_backend.model.Review;
import com.rev.lms_backend.model.ReviewId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, ReviewId> {

    // Reviews are scoped to a single class by its classId. (An earlier version
    // spanned a "category" to group the same class across iterations, but the
    // seed data's categories are unreliable, so we match the class directly.)

    @Query("""
        SELECT r
        FROM Review r
        WHERE r.classId = :classId
    """)
    List<Review> findByClassId(@Param("classId") Integer classId);

    @Query("""
        SELECT AVG(r.rating)
        FROM Review r
        WHERE r.classId = :classId
    """)
    Double averageRatingByClassId(@Param("classId") Integer classId);

    @Query("""
        SELECT COUNT(r)
        FROM Review r
        WHERE r.classId = :classId
    """)
    long countByClassId(@Param("classId") Integer classId);

}
