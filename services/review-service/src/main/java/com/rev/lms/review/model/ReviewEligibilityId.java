package com.rev.lms.review.model;

import java.io.Serializable;
import java.util.Objects;

public class ReviewEligibilityId implements Serializable {
    private Integer classId;
    private Integer userId;

    public ReviewEligibilityId() {
    }

    public ReviewEligibilityId(Integer classId, Integer userId) {
        this.classId = classId;
        this.userId = userId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof ReviewEligibilityId that)) return false;
        return Objects.equals(classId, that.classId) && Objects.equals(userId, that.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(classId, userId);
    }
}
