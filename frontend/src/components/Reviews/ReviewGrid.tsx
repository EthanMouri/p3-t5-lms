import { Fragment, useEffect, useRef, useState } from "react";
import { getReviewsByClassId } from "../../api/ReviewAPIService";
import Review from "./Review";
import { getVisiblePageNumbers } from "./reviewPagination";
import type { ReviewData } from "./Review";

const MAX_REVIEWS_PER_PAGE = 3;
const REVIEW_CARD_MIN_WIDTH = 350;
const REVIEW_GRID_GAP = 20;

function ReviewGrid({ classId }: { classId: number }) {
    const [loadResult, setLoadResult] = useState<{
        classId: number;
        reviews: ReviewData[];
        error?: string;
    } | null>(null);
    const [page, setPage] = useState(1);
    const [reviewsPerPage, setReviewsPerPage] = useState(MAX_REVIEWS_PER_PAGE);
    const reviewsPerPageRef = useRef(MAX_REVIEWS_PER_PAGE);
    const reviewGridRef = useRef<HTMLDivElement>(null);
    const loading = loadResult?.classId !== classId;
    const reviews = loading ? [] : loadResult.reviews;
    const error = loading ? null : loadResult.error ?? null;

    useEffect(() => {
        let active = true;

        getReviewsByClassId(classId)
            .then((reviews) => {
                if (active) {
                    setLoadResult({ classId, reviews });
                    setPage(1);
                }
            })
            .catch((failure: unknown) => {
                if (active) {
                    setLoadResult({
                        classId,
                        reviews: [],
                        error:
                            failure instanceof Error
                                ? failure.message
                                : "Could not load reviews.",
                    });
                    setPage(1);
                }
            })

        return () => {
            active = false;
        };
    }, [classId]);

    useEffect(() => {
        const grid = reviewGridRef.current;
        if (!grid || loading || reviews.length === 0) return;

        const updatePageCapacity = () => {
            const firstReview = grid.firstElementChild;
            const reviewWidth =
                firstReview instanceof HTMLElement
                    ? firstReview.getBoundingClientRect().width
                    : REVIEW_CARD_MIN_WIDTH;
            const columns = Math.max(
                1,
                Math.min(
                    MAX_REVIEWS_PER_PAGE,
                    Math.floor(
                        (grid.clientWidth + REVIEW_GRID_GAP) /
                            (reviewWidth + REVIEW_GRID_GAP)
                    )
                )
            );

            if (columns !== reviewsPerPageRef.current) {
                reviewsPerPageRef.current = columns;
                setReviewsPerPage(columns);
                setPage(1);
            }
        };

        const resizeObserver = new ResizeObserver(updatePageCapacity);
        resizeObserver.observe(grid);
        if (grid.firstElementChild) {
            resizeObserver.observe(grid.firstElementChild);
        }
        return () => resizeObserver.disconnect();
    }, [loading, reviews.length]);

    if (loading) return <p>Loading reviews...</p>;
    if (error) return <p role="alert">{error}</p>;
    if (reviews.length === 0) return <p>No reviews for this class yet.</p>;

    const sortedReviews = [...reviews].sort(
        (a, b) =>
            (b.likes - b.dislikes) - (a.likes - a.dislikes)
    );
    const totalPages = Math.ceil(reviews.length / reviewsPerPage);
    const visibleReviews = sortedReviews.slice(
        (page - 1) * reviewsPerPage,
        page * reviewsPerPage
    );
    const pageButtonStyle = {
        minWidth: "34px",
        height: "34px",
        padding: "0 8px",
        border: "1px solid #ddd",
        borderRadius: "6px",
        backgroundColor: "white",
        cursor: "pointer",
    };

    return (
        <div style={{ margin: "0 auto", padding: "20px" }}>
            <div
                ref={reviewGridRef}
                style={{
                    display: "grid",
                    gridTemplateColumns: `repeat(auto-fill, minmax(max(${REVIEW_CARD_MIN_WIDTH}px, 25vw), 1fr))`,
                    gap: `${REVIEW_GRID_GAP}px`,
                }}
            >
                {visibleReviews.map((review) => (
                    <Review
                        key={`${review.userId}-${review.classId}`}
                        initialReview={review}
                        expandToGrid={reviewsPerPage < MAX_REVIEWS_PER_PAGE}
                    />
                ))}
            </div>
            {totalPages > 1 && (
                <nav
                    aria-label="Review pages"
                    style={{
                        display: "flex",
                        justifyContent: "flex-end",
                        alignItems: "center",
                        gap: "4px",
                        marginTop: "8px",
                    }}
                >
                    <button
                        type="button"
                        aria-label="Previous page"
                        disabled={page === 1}
                        onClick={() => setPage((current) => current - 1)}
                        style={{
                            ...pageButtonStyle,
                            opacity: page === 1 ? 0.4 : 1,
                        }}
                    >
                        &larr;
                    </button>
                    {getVisiblePageNumbers(page, totalPages).map(
                        (pageNumber, index, pageNumbers) => (
                            <Fragment key={pageNumber}>
                                {index > 0 &&
                                    pageNumber - pageNumbers[index - 1] > 1 && (
                                        <span aria-hidden="true">...</span>
                                    )}
                                <button
                                    type="button"
                                    aria-label={`Page ${pageNumber}`}
                                    aria-current={
                                        pageNumber === page ? "page" : undefined
                                    }
                                    disabled={pageNumber === page}
                                    onClick={() => setPage(pageNumber)}
                                    style={{
                                        ...pageButtonStyle,
                                        backgroundColor:
                                            pageNumber === page
                                                ? "#2563eb"
                                                : "white",
                                        borderColor:
                                            pageNumber === page
                                                ? "#2563eb"
                                                : "#ddd",
                                        color:
                                            pageNumber === page
                                                ? "white"
                                                : "#374151",
                                        fontWeight:
                                            pageNumber === page ? 600 : 400,
                                    }}
                                >
                                    {pageNumber}
                                </button>
                            </Fragment>
                        )
                    )}
                    <button
                        type="button"
                        aria-label="Next page"
                        disabled={page === totalPages}
                        onClick={() => setPage((current) => current + 1)}
                        style={{
                            ...pageButtonStyle,
                            opacity: page === totalPages ? 0.4 : 1,
                        }}
                    >
                        &rarr;
                    </button>
                </nav>
            )}
        </div>
    );
}

export default ReviewGrid;