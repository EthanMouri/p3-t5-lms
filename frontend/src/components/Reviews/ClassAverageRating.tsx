import { useEffect, useState } from 'react';
import { getAverageRating } from '../../api/ReviewAPIService';
import StarRating from './StarRating';

/**
 * Self-fetching average-rating badge for a class. Renders the fractional
 * {@link StarRating} once the category-wide average is loaded. Stays silent
 * (renders nothing) while loading or on error, so it can be dropped into any
 * card without disrupting layout.
 */
export default function ClassAverageRating({ classId }: { classId: number }) {
  const [state, setState] = useState<{ average: number; count: number } | null>(null);

  useEffect(() => {
    let active = true;
    getAverageRating(classId)
      .then((result) => {
        if (active) setState({ average: result.average, count: result.count });
      })
      .catch(() => {
        if (active) setState(null);
      });
    return () => {
      active = false;
    };
  }, [classId]);

  if (!state) return null;
  return <StarRating value={state.average} count={state.count} />;
}
