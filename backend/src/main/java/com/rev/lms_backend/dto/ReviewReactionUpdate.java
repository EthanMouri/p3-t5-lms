package com.rev.lms_backend.dto;

public class ReviewReactionUpdate {

    private String previousReaction;
    private String reaction;

    public String getPreviousReaction() {
        return previousReaction;
    }

    public void setPreviousReaction(String previousReaction) {
        this.previousReaction = previousReaction;
    }

    public String getReaction() {
        return reaction;
    }

    public void setReaction(String reaction) {
        this.reaction = reaction;
    }
}
