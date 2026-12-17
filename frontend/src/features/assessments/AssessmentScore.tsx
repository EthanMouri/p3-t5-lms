/** One score label reused in module rows, student results, and teacher rosters. */
import { formatAssessmentScore, scoreBand } from "./assessment";
import type { Score } from "./assessment";
export default function AssessmentScore({ score }: { score: Score }) {
  return (
    <span className={`assessment-score assessment-score--${scoreBand(score)}`}>
      {formatAssessmentScore(score)}
    </span>
  );
}
