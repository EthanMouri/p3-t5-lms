/** Shows only the logged-in student's assessment history; managers use a safe question preview. */
import { useCallback } from "react";
import { Link, useParams } from "react-router";
import { useAuth } from "../../hooks/useAuth";
import { courseModulesPath } from "../learningContent/learningContent";
import { detail } from "./assessmentApi";
import {
  availability,
  attemptPath,
  dateLabel,
  previewPath,
  rosterPath,
} from "./assessment";
import {
  useAssessmentResource,
  useAssessmentClock,
} from "./useAssessmentResource";
import AssessmentScore from "./AssessmentScore";

import AssessmentStartButton from "./AssessmentStartButton";
import "../../styles/Modules/CourseModules.css";
import "./assessments.css";
export default function AssessmentDetailPage() {
  const id = Number(useParams().assessmentId);
  const { user } = useAuth();
  const load = useCallback(() => detail(id), [id]);
  const { data, error } = useAssessmentResource(`detail:${id}`, load);
  const now = useAssessmentClock();
  if (!data)
    return (
      <main className="assessment-page">
        <p role={error ? "alert" : "status"}>
          {error ?? "Loading assessment…"}
        </p>
      </main>
    );
  const a = data.assessment;
  const manager = user?.role !== "STUDENT";
  return (
    <main className="assessment-page">
      <Link className="learning-back" to={courseModulesPath(a.courseId)}>
        ← Back to modules
      </Link>
      <h1>{a.title}</h1>
      <p>{a.description}</p>
      <p>
        Opens On: {dateLabel(a.startAt)} · Due By: {dateLabel(a.dueAt)}
      </p>
      <p>
        {a.timeLimitMinutes
          ? `${a.timeLimitMinutes} minute time limit`
          : "No time limit"}{" "}
        · {a.maxAttempts} attempts per student
      </p>
      {manager ? (
        <div className="assessment-actions">
          <Link
            className="learning-button learning-button--secondary"
            to={previewPath(id)}
          >
            Student preview
          </Link>
          <Link
            className="learning-button learning-button--secondary"
            to={rosterPath(id)}
          >
            View student results
          </Link>
        </div>
      ) : (
        <>
          <p>{a.attemptsRemaining} attempts left</p>
          <AssessmentStartButton
            assessment={a}
            className="learning-button learning-button--create"
            label={
              a.activeAttemptId
                ? "Resume assessment"
                : data.attempts.length
                  ? "Start next attempt"
                  : "Start assessment"
            }
            disabled={
              a.archived || availability(a, now) !== "open" ||
              (!a.activeAttemptId && a.attemptsRemaining === 0)
            }
          />
          {a.latestScore && (
            <p>
              Latest score: <AssessmentScore score={a.latestScore} />
            </p>
          )}
          {data.attempts.map((attempt, index) => (
            <section className="m4-card" key={attempt.attemptId}>
              <h2>Attempt {index + 1}</h2>
              {attempt.status === "SUBMITTED" ? (
                <>
                  <AssessmentScore
                    score={{
                      earnedPoints: attempt.earnedPoints ?? 0,
                      totalPoints: attempt.totalPoints,
                    }}
                  />
                  <p>Submitted {dateLabel(attempt.submittedAt!)}</p>
                  {attempt.feedback && (
                    <p className="assessment-feedback">
                      Teacher feedback: {attempt.feedback}
                    </p>
                  )}
                  <Link to={attemptPath(id, attempt.attemptId)}>
                    Review your answers
                  </Link>
                </>
              ) : (
                <Link to={attemptPath(id, attempt.attemptId)}>
                  Resume saved attempt
                </Link>
              )}
            </section>
          ))}
        </>
      )}
    </main>
  );
}
