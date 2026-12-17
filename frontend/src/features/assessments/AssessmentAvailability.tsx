/** Prominent date and allowance badges, using the same server-adjusted clock as the module row. */
import { LuCalendarClock, LuClipboardCheck } from "react-icons/lu";
import { availability } from "./assessment";
import type { AssessmentSummary } from "./assessment";
export default function AssessmentAvailability({
  assessment,
  now,
}: {
  assessment: AssessmentSummary;
  now: number;
}) {
  const state = availability(assessment, now);
  const date = new Date(
    state === "future" ? assessment.startAt : assessment.dueAt,
  );
  const label =
    state === "future"
      ? "Opens On"
      : state === "closed"
        ? "Closed On"
        : "Due By";
  return (
    <div className="assessment-row-metadata">
      <div className={`assessment-date-badge assessment-date-badge--${state}`}>
        <LuCalendarClock aria-hidden="true" />
        <div>
          <span className="assessment-badge-label">{label}</span>
          <strong>
            {date.toLocaleDateString(undefined, {
              month: "short",
              day: "numeric",
              year: "numeric",
            })}
          </strong>
          <span>
            {date.toLocaleTimeString(undefined, {
              hour: "numeric",
              minute: "2-digit",
            })}
          </span>
        </div>
      </div>
      <div
        className={`assessment-attempt-badge ${assessment.attemptsRemaining === 0 ? "is-exhausted" : ""}`}
      >
        <LuClipboardCheck aria-hidden="true" />
        <div>
          <strong>{assessment.attemptsRemaining}</strong>
          <span>
            {assessment.attemptsRemaining === 1
              ? "attempt left"
              : "attempts left"}
          </span>
          {assessment.activeAttemptId && <small>In progress</small>}
        </div>
      </div>
    </div>
  );
}
