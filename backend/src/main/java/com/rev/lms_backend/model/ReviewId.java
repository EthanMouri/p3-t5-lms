package com.rev.lms_backend.model;

import java.io.Serializable;
import java.util.Objects;

public class ReviewId implements Serializable {

    private Integer userId;
    private Integer classId;

    public ReviewId() {
    }

    public ReviewId(Integer userId, Integer classId) {
        this.userId = userId;
        this.classId = classId;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public Integer getClassId() {
        return classId;
    }

    public void setClassId(Integer classId) {
        this.classId = classId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ReviewId)) {
            return false;
        }
        ReviewId that = (ReviewId) other;
        return Objects.equals(userId, that.userId)
                && Objects.equals(classId, that.classId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, classId);
    }
}
