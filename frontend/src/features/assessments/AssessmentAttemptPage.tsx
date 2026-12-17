/** Loads the logged-in student's attempt; the form handles saved answers and timing. */
import { useCallback } from "react";
import { useParams } from "react-router";
import { loadAttempt } from "./assessmentApi";
import { useAssessmentResource } from "./useAssessmentResource";
import AssessmentAttemptForm from "./AssessmentAttemptForm";

import "../../styles/Modules/CourseModules.css";
import "./assessments.css";
export default function AssessmentAttemptPage() {
  const p = useParams();
  const id = Number(p.assessmentId);
  const attempt = p.attemptId ?? "";
  const load = useCallback(() => loadAttempt(id, attempt), [id, attempt]);
  const { data, error } = useAssessmentResource(
    `attempt:${id}:${attempt}`,
    load,
  );
  return (
    <main className="assessment-page">
      {error ? (
        <p role="alert" className="learning-error">
          {error}
        </p>
      ) : data ? (
        <AssessmentAttemptForm key={data.attemptId} initial={data} />
      ) : (
        <p role="status">Loading your saved attempt…</p>
      )}
    </main>
  );
}
