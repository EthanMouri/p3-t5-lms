import { useState } from 'react';
import ClassAverageRating from './ClassAverageRating';
import ReviewGrid from './ReviewGrid';
import WriteReview from './Write_Review';

interface ClassReviewsSectionProps {
  classId: number;
  className: string;
  userId: number;
  /** Students may leave/edit a review; others see the average and list only. */
  canReview: boolean;
}

/**
 * Inline reviews block for the bottom of a class page: the category-wide
 * average, an optional write/edit form (students), and the paginated list.
 * A submit bumps {@link refreshKey} so the average and list re-fetch.
 */
export default function ClassReviewsSection({
  classId,
  className,
  userId,
  canReview,
}: ClassReviewsSectionProps) {
  const [refreshKey, setRefreshKey] = useState(0);

  return (
    <section aria-label="Class reviews" style={{ marginTop: 40 }}>
      <header style={{ display: 'flex', alignItems: 'center', gap: 12, flexWrap: 'wrap' }}>
        <h2 style={{ margin: 0 }}>Reviews</h2>
        <ClassAverageRating key={`avg-${refreshKey}`} classId={classId} />
      </header>

      {canReview && (
        <WriteReview
          userId={userId}
          classId={classId}
          className={className}
          onSubmit={() => setRefreshKey((key) => key + 1)}
        />
      )}

      <ReviewGrid key={`grid-${refreshKey}`} classId={classId} />
    </section>
  );
}
