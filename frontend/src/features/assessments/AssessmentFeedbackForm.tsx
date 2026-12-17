/** Saves teacher/admin feedback for one submitted attempt without changing its score. */
import { useState } from "react";
import type { Attempt, RosterStudent } from "./assessment";
import { feedback } from "./assessmentApi";
import { getLearningContentErrorMessage } from "../../utils/getLearningContentErrorMessage";
export default function AssessmentFeedbackForm({
  attempt,
  student,
  id,
}: {
  attempt: Attempt;
  student: RosterStudent;
  id: number;
}) {
  const [text, setText] = useState(attempt.feedback ?? "");
  const [pending, setPending] = useState(false);
  const [message, setMessage] = useState("");
  async function save() {
    setPending(true);
    try {
      await feedback(id, student.id, attempt.attemptId, text);
      setMessage("Feedback saved.");
    } catch (e) {
      setMessage(getLearningContentErrorMessage(e));
    } finally {
      setPending(false);
    }
  }
  return (
    <div>
      <label>
        Feedback for {student.name}
        <textarea
          value={text}
          maxLength={2000}
          onChange={(e) => setText(e.target.value)}
        />
      </label>
      <button
        type="button"
        className="learning-button learning-button--secondary"
        disabled={pending}
        onClick={() => void save()}
      >
        {pending ? "Saving…" : "Save feedback"}
      </button>
      <p role="status">{message}</p>
    </div>
  );
}
