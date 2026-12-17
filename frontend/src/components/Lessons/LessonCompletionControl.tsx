/** Saves the current account's private lesson completion; no student/user ID is sent by the browser. */
import { useState } from "react";
import ProgressIndicator from "../shared/ProgressIndicator";
import { completeLesson } from "../../features/assessments/assessmentApi";
import { getLearningContentErrorMessage } from "../../utils/getLearningContentErrorMessage";
export default function LessonCompletionControl({
  course,
  lesson,
  initial,
  taught = false,
}: {
  course: number;
  lesson: string;
  initial: boolean;
  taught?: boolean;
}) {
  const [done, setDone] = useState(initial);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState("");
  async function toggle() {
    setPending(true);
    setError("");
    try {
      await completeLesson(course, lesson, !done);
      setDone(!done);
    } catch (e) {
      setError(getLearningContentErrorMessage(e));
    } finally {
      setPending(false);
    }
  }
  return (
    <div>
      <ProgressIndicator
        state={done ? "complete" : "not-started"}
        label={
          done
            ? taught
              ? "Mark lesson not taught"
              : "Mark lesson not complete"
            : taught
              ? "Mark lesson taught"
              : "Mark lesson complete"
        }
        onToggle={() => void toggle()}
        disabled={pending}
      />
      {error && (
        <p role="alert" className="learning-error">
          {error}
        </p>
      )}
    </div>
  );
}
