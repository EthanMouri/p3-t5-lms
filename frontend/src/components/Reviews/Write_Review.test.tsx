import { act, fireEvent, render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import {
    getReviewByStudentIdAndClassId,
    postReview,
    putReview,
} from "../../api/ReviewAPIService";
import type { ReviewSubmission } from "../../api/ReviewAPIService";
import WriteReview from "./Write_Review";

vi.mock("../../api/ReviewAPIService", () => ({
    getReviewByStudentIdAndClassId: vi.fn(),
    postReview: vi.fn(),
    putReview: vi.fn(),
}));

const lookup = vi.mocked(getReviewByStudentIdAndClassId);
const create = vi.mocked(postReview);
const update = vi.mocked(putReview);
const props = { userId: 31, classId: 2, className: "Java Foundations" };
const review: ReviewSubmission = {
    userId: 31,
    classId: 2,
    rating: 5,
    teacherScore: 5,
    contentScore: 5,
    pacingScore: 5,
    reviewText: "Original review",
};

describe("WriteReview", () => {
    beforeEach(() => {
        vi.resetAllMocks();
        lookup.mockResolvedValue(null);
        create.mockResolvedValue(undefined);
        update.mockResolvedValue(undefined);
    });

    it("switches from creating to editing immediately after a successful submit", async () => {
        const onSubmit = vi.fn();
        render(<WriteReview {...props} onSubmit={onSubmit} />);
        const submit = await screen.findByRole("button", { name: "Submit Review" });
        fireEvent.change(screen.getByLabelText(/Feedback/), {
            target: { value: review.reviewText },
        });
        fireEvent.click(submit);

        const edit = await screen.findByRole("button", { name: "Edit Review" });
        expect(create).toHaveBeenCalledExactlyOnceWith(review);
        expect(onSubmit).toHaveBeenCalledExactlyOnceWith({
            ...review,
            className: props.className,
            instructorName: undefined,
        });
        expect(update).not.toHaveBeenCalled();
        expect(screen.getByLabelText(/Feedback/)).toHaveValue(review.reviewText);

        fireEvent.change(screen.getByLabelText(/Feedback/), {
            target: { value: "Updated review" },
        });
        fireEvent.click(edit);
        await screen.findByRole("button", { name: "Edit Review" });
        expect(update).toHaveBeenCalledExactlyOnceWith({
            ...review,
            reviewText: "Updated review",
        });
        expect(create).toHaveBeenCalledTimes(1);
        expect(onSubmit).toHaveBeenCalledTimes(2);
        expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    });

    it("uses the edit API when the student already has a review", async () => {
        lookup.mockResolvedValue(review);
        render(<WriteReview {...props} />);
        fireEvent.click(await screen.findByRole("button", { name: "Edit Review" }));
        await screen.findByRole("button", { name: "Edit Review" });
        expect(update).toHaveBeenCalledExactlyOnceWith(review);
        expect(create).not.toHaveBeenCalled();
    });

    it("blocks another form submission while the first POST is pending", async () => {
        let finish!: () => void;
        create.mockReturnValue(new Promise<void>((resolve) => { finish = resolve; }));
        render(<WriteReview {...props} />);
        const submit = await screen.findByRole("button", { name: "Submit Review" });
        const form = submit.closest("form")!;
        act(() => {
            fireEvent.submit(form);
            fireEvent.submit(form);
        });
        expect(create).toHaveBeenCalledTimes(1);
        expect(screen.getByRole("button", { name: "Saving..." })).toBeDisabled();
        await act(async () => { finish(); });
        expect(await screen.findByRole("button", { name: "Edit Review" })).toBeEnabled();
    });

    it("does not enter edit mode when creation fails", async () => {
        create.mockRejectedValueOnce(new Error("Review unavailable"));
        const onSubmit = vi.fn();
        render(<WriteReview {...props} onSubmit={onSubmit} />);
        fireEvent.click(await screen.findByRole("button", { name: "Submit Review" }));
        expect(await screen.findByRole("alert")).toHaveTextContent("Review unavailable");
        expect(onSubmit).not.toHaveBeenCalled();
        expect(update).not.toHaveBeenCalled();
        fireEvent.click(screen.getByRole("button", { name: "Submit Review" }));
        expect(await screen.findByRole("button", { name: "Edit Review" })).toBeEnabled();
        expect(create).toHaveBeenCalledTimes(2);
        expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    });

    it("starts a new form when navigating to another course", async () => {
        const { rerender } = render(<WriteReview {...props} />);
        fireEvent.click(await screen.findByRole("button", { name: "Submit Review" }));
        await screen.findByRole("button", { name: "Edit Review" });
        rerender(<WriteReview {...props} classId={3} className="SQL" />);
        fireEvent.click(await screen.findByRole("button", { name: "Submit Review" }));
        await screen.findByRole("button", { name: "Edit Review" });
        expect(create).toHaveBeenCalledTimes(2);
        expect(create).toHaveBeenLastCalledWith(expect.objectContaining({ classId: 3 }));
        expect(update).not.toHaveBeenCalled();
    });
});
