package com.rev.lms.review.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "review_eligibility")
@IdClass(ReviewEligibilityId.class)
public class ReviewEligibility {
    @Id
    @Column(name = "class_id", nullable = false)
    private Integer classId;

    @Id
    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(name = "completed_at", nullable = false)
    private LocalDateTime completedAt;

    @Column(name = "enrollment_id")
    private String enrollmentId;

    public String getEnrollmentId() { return enrollmentId; }
    public void setEnrollmentId(String enrollmentId) { this.enrollmentId = enrollmentId; }

    public ReviewEligibility() {
    }

    public ReviewEligibility(Integer classId, Integer userId, LocalDateTime completedAt) {
        this.classId = classId;
        this.userId = userId;
        this.completedAt = completedAt;
    }

    public Integer getClassId() {
        return classId;
    }

    public void setClassId(Integer classId) {
        this.classId = classId;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }
}
