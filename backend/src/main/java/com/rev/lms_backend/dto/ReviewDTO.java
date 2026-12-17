package com.rev.lms_backend.dto;

import java.time.LocalDate;

public class ReviewDTO {
    private Integer userId;
    private Integer classId;

    private String className;
    private String instructorName;

    private Integer rating;
    private Integer teacherScore;
    private Integer contentScore;
    private Integer pacingScore;

    private String reviewText;

    private Integer likes;
    private Integer dislikes;

    private String reviewerName;

    private LocalDate createdAt;
    private LocalDate modifiedAt;

    private String userReaction;

    public ReviewDTO() {
    }

    public ReviewDTO(
            Integer userId,
            Integer classId,
            String className,
            String instructorName,
            Integer rating,
            Integer teacherScore,
            Integer contentScore,
            Integer pacingScore,
            String reviewText,
            Integer likes,
            Integer dislikes,
            String reviewerName,
            LocalDate createdAt,
            LocalDate modifiedAt,
            String userReaction) {

        this.userId = userId;
        this.classId = classId;
        this.className = className;
        this.instructorName = instructorName;
        this.rating = rating;
        this.teacherScore = teacherScore;
        this.contentScore = contentScore;
        this.pacingScore = pacingScore;
        this.reviewText = reviewText;
        this.likes = likes;
        this.dislikes = dislikes;
        this.reviewerName = reviewerName;
        this.createdAt = createdAt;
        this.modifiedAt = modifiedAt;
        this.userReaction = userReaction;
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

    public String getClassName() {
        return className;
    }

    public void setClassName(String className) {
        this.className = className;
    }

    public String getInstructorName() {
        return instructorName;
    }

    public void setInstructorName(String instructorName) {
        this.instructorName = instructorName;
    }

    public Integer getRating() {
        return rating;
    }

    public void setRating(Integer rating) {
        this.rating = rating;
    }

    public Integer getTeacherScore() {
        return teacherScore;
    }

    public void setTeacherScore(Integer teacherScore) {
        this.teacherScore = teacherScore;
    }

    public Integer getContentScore() {
        return contentScore;
    }

    public void setContentScore(Integer contentScore) {
        this.contentScore = contentScore;
    }

    public Integer getPacingScore() {
        return pacingScore;
    }

    public void setPacingScore(Integer pacingScore) {
        this.pacingScore = pacingScore;
    }

    public String getReviewText() {
        return reviewText;
    }

    public void setReviewText(String reviewText) {
        this.reviewText = reviewText;
    }

    public Integer getLikes() {
        return likes;
    }

    public void setLikes(Integer likes) {
        this.likes = likes;
    }

    public Integer getDislikes() {
        return dislikes;
    }

    public void setDislikes(Integer dislikes) {
        this.dislikes = dislikes;
    }

    public String getReviewerName() {
        return reviewerName;
    }

    public void setReviewerName(String reviewerName) {
        this.reviewerName = reviewerName;
    }

    public LocalDate getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDate createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDate getModifiedAt() {
        return modifiedAt;
    }

    public void setModifiedAt(LocalDate modifiedAt) {
        this.modifiedAt = modifiedAt;
    }

    public String getUserReaction() {
        return userReaction;
    }

    public void setUserReaction(String userReaction) {
        this.userReaction = userReaction;
    }
}
