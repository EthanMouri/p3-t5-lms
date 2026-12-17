/** Asks before reserving an attempt; retries reuse one request UUID to avoid duplicate starts. */
import { useRef, useState } from "react";
import { useNavigate } from "react-router";
import ConfirmationDialog from "../../components/shared/ConfirmationDialog";
import { getLearningContentErrorMessage } from "../../utils/getLearningContentErrorMessage";
import { start } from "./assessmentApi";
import { attemptPath } from "./assessment";
import type { AssessmentSummary } from "./assessment";
export default function AssessmentStartButton({
  assessment,
  disabled = false,
  className = "learning-assessment-title",
  label,
}: {
  assessment: AssessmentSummary;
  disabled?: boolean;
  className?: string;
  label?: string;
}) {
  const navigate = useNavigate();
  const request = useRef<string | null>(null);
  const [open, setOpen] = useState(false);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState("");
  async function begin() {
    setPending(true);
    setError("");
    request.current ??= crypto.randomUUID();
    try {
      const a = await start(assessment.id, request.current);
      navigate(attemptPath(assessment.id, a.attemptId));
    } catch (e) {
      setError(getLearningContentErrorMessage(e));
    } finally {
      setPending(false);
    }
  }
  return (
    <>
      <button
        type="button"
        className={className}
        disabled={disabled}
        onClick={() => setOpen(true)}
      >
        {label ?? assessment.title}
      </button>
      {open && (
        <ConfirmationDialog
          title={
            assessment.activeAttemptId
              ? "Resume this assessment?"
              : "Start this assessment?"
          }
          description={`${assessment.questionCount} questions · ${assessment.timeLimitMinutes ? `${assessment.timeLimitMinutes} minute time limit` : "No time limit"}. ${assessment.activeAttemptId ? "Your saved attempt will resume with its original deadline." : `Starting uses one of your ${assessment.attemptsRemaining} remaining attempts.`} All attempts end by the due date. Unanswered questions earn zero.`}
          confirmLabel={assessment.activeAttemptId ? "Resume" : "Start"}
          confirmTone="create"
          pendingLabel="Opening…"
          pending={pending}
          error={error}
          onCancel={() => {
            setOpen(false);
            setError("");
          }}
          onConfirm={() => void begin()}
        />
      )}
    </>
  );
}
