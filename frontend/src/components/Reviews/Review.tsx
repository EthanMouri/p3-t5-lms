import { useState } from "react";
import {
    putReviewReaction,
    type ReviewReaction,
} from "../../api/ReviewAPIService";

export interface ReviewData {
    userId: number;
    classId: number;

    className: string;
    instructorName?: string;

    rating: number;
    teacherScore: number;
    contentScore: number;
    pacingScore: number;

    reviewText: string;

    likes: number;
    dislikes: number;

    reviewerName: string;

    createdAt: string;
    modifiedAt: string;

    userReaction?: ReviewReaction;
}

interface ReviewProps {
    initialReview?: ReviewData;
    expandToGrid?: boolean;
}

const defaultReview: ReviewData = {
    userId: 100,
    classId: 1,
    className: "Full Stack Web Development",
    instructorName: "Dr. Sarah Chen",
    rating: 3,
    teacherScore: 5,
    contentScore: 4,
    pacingScore: 3,
    reviewText:
        "Excellent instructor. The assessments reinforced the material well.",
    likes: 12,
    dislikes: 1,
    reviewerName: "John Doe",
    createdAt: "2026-11-01",
    modifiedAt: "2026-11-01",
    userReaction: null,
};

function Review({
    initialReview = defaultReview,
    expandToGrid = false,
}: ReviewProps) {
    const [review, setReview] = useState<ReviewData>(initialReview);
    const [updatingReaction, setUpdatingReaction] = useState(false);
    const [reactionError, setReactionError] = useState<string | null>(null);

    async function updateReaction(reaction: "LIKE" | "DISLIKE") {
        const previousReaction = review.userReaction ?? null;
        const nextReaction: ReviewReaction =
            previousReaction === reaction ? null : reaction;

        setUpdatingReaction(true);
        setReactionError(null);
        try {
            const counts = await putReviewReaction(
                review.userId,
                review.classId,
                previousReaction,
                nextReaction
            );
            setReview((current) => ({
                ...current,
                ...counts,
                userReaction: nextReaction,
            }));
        } catch (failure: unknown) {
            setReactionError(
                failure instanceof Error
                    ? failure.message
                    : "Could not update your reaction."
            );
        } finally {
            setUpdatingReaction(false);
        }
    }

    function renderStars(rating:number){
        return "★".repeat(rating) + "☆".repeat(5 - rating);
    }

    return (
        <div
            style={{
                width: expandToGrid ? "100%" : "max(350px, 25vw)",
                boxSizing: "border-box",
                margin: "0 auto",
                padding: "20px",
            }}
        >
            <article
                style={{
                    border: "1px solid #ddd",
                    borderRadius: "8px",
                    padding: "16px",
                    marginBottom: "16px",
                }}
            >
                <div
                    style={{
                        display: "flex",
                        justifyContent: "space-between",
                        marginBottom: "12px",
                    }}
                >
                    <strong>{review.reviewerName}</strong>

                    <span>
                        {new Date(review.createdAt).toLocaleDateString()}
                    </span>
                </div>

                <h2>{review.className}</h2>
                <p>Instructor: {review.instructorName}</p>

                <div
                    style={{
                        fontSize: "20px",
                        color: "#f59e0b",
                        marginBottom: "12px",
                    }}
                >
                    {renderStars(review.rating)}
                </div>

                <div
                    style={{
                        display: "flex",
                        gap: "20px",
                        marginBottom: "12px",
                    }}
                >
                    <span>Teacher: {review.teacherScore}/5</span>
                    <span>Content: {review.contentScore}/5</span>
                    <span>Pacing: {review.pacingScore}/5</span>
                </div>

                <p>{review.reviewText}</p>

                <div
                    style={{
                        display: "flex",
                        gap: "10px",
                        marginTop: "12px",
                    }}
                >
                    <button
                        onClick={() => void updateReaction("LIKE")}
                        disabled={updatingReaction}
                        style={{
                            backgroundColor:
                                review.userReaction === "LIKE"
                                    ? "#16a34a"
                                    : "#e5e7eb",
                            color:
                                review.userReaction === "LIKE"
                                    ? "white"
                                    : "black",
                            border: "none",
                            padding: "8px 12px",
                            borderRadius: "4px",
                            cursor: "pointer",
                        }}
                    >
                        👍 {review.likes}
                    </button>

                    <button
                        onClick={() => void updateReaction("DISLIKE")}
                        disabled={updatingReaction}
                        style={{
                            backgroundColor:
                                review.userReaction === "DISLIKE"
                                    ? "#dc2626"
                                    : "#e5e7eb",
                            color:
                                review.userReaction === "DISLIKE"
                                    ? "white"
                                    : "black",
                            border: "none",
                            padding: "8px 12px",
                            borderRadius: "4px",
                            cursor: "pointer",
                        }}
                    >
                        👎 {review.dislikes}
                    </button>
                </div>
                {reactionError && <p role="alert">{reactionError}</p>}
            </article>
        </div>
    );
}

export default Review;