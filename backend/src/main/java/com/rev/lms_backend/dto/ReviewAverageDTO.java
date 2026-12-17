package com.rev.lms_backend.dto;

/**
 * Average overall rating for a single class, with the number of reviews that
 * produced it. Subscores (teacher/content/pacing) are intentionally excluded.
 */
public class ReviewAverageDTO {

    private Integer classId;
    private double average;
    private long count;

    public ReviewAverageDTO() {
    }

    public ReviewAverageDTO(Integer classId, double average, long count) {
        this.classId = classId;
        this.average = average;
        this.count = count;
    }

    public Integer getClassId() {
        return classId;
    }

    public void setClassId(Integer classId) {
        this.classId = classId;
    }

    public double getAverage() {
        return average;
    }

    public void setAverage(double average) {
        this.average = average;
    }

    public long getCount() {
        return count;
    }

    public void setCount(long count) {
        this.count = count;
    }
}
