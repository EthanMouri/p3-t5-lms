import './StarRating.css';

interface StarRatingProps {
  /** Average rating, 0–5 (may be fractional, e.g. 4.3). */
  value: number;
  /** Optional review count; pass 0 to show the "no ratings yet" state. */
  count?: number;
}

/**
 * Read-only star display that renders *fractional* values by clipping a gold
 * star layer over a gray one (e.g. 4.3 → 4.3 stars filled).
 */
export default function StarRating({ value, count }: StarRatingProps) {
  if (count === 0) {
    return <span className="star-rating--empty">No ratings yet</span>;
  }

  const clamped = Math.max(0, Math.min(5, value));
  const fillPct = (clamped / 5) * 100;

  return (
    <span className="star-rating" title={`${clamped.toFixed(1)} out of 5`}>
      <span className="star-rating-stars" aria-hidden="true">
        <span className="star-rating-empty">★★★★★</span>
        <span className="star-rating-fill" style={{ width: `${fillPct}%` }}>★★★★★</span>
      </span>
      <span className="star-rating-value">
        {clamped.toFixed(1)}
        {typeof count === 'number' && <span className="star-rating-count"> ({count})</span>}
      </span>
    </span>
  );
}
