import api from "./axios";
import type { ReviewData } from "../components/Reviews/Review";

export interface ReviewSubmission {
    userId: number;
    classId: number;
    rating: number;
    teacherScore: number;
    contentScore: number;
    pacingScore: number;
    reviewText: string;
}

export type ReviewReaction = "LIKE" | "DISLIKE" | null;

export async function getReviewsByClassId(
    classId: number
): Promise<ReviewData[]> {
    const response = await api.get<ReviewData[]>(`reviews/${classId}`);
    return response.data;
}

export interface ReviewAverage {
    classId: number;
    average: number;
    count: number;
}

export async function getAverageRating(
    classId: number
): Promise<ReviewAverage> {
    const response = await api.get<ReviewAverage>(`reviews/average/${classId}`);
    return response.data;
}

export async function getReviewByStudentIdAndClassId(
    studentId: number,
    classId: number
): Promise<ReviewSubmission | null> {
    const response = await api.get<ReviewSubmission | null>(
        `reviews/${studentId}/${classId}`
    );
    return response.data || null;
}

export async function postReview(
    review: ReviewSubmission
): Promise<void> {
    await api.post("reviews", review);
}

export async function putReview(
    review: ReviewSubmission
): Promise<void> {
    await api.put(
        `reviews/${review.userId}/${review.classId}`,
        review
    );
}

export async function putReviewReaction(
    userId: number,
    classId: number,
    previousReaction: ReviewReaction,
    reaction: ReviewReaction
): Promise<{ likes: number; dislikes: number }> {
    const response = await api.put<{ likes: number; dislikes: number }>(
        `reviews/reaction/${userId}/${classId}`,
        { previousReaction, reaction }
    );
    return response.data;
}
