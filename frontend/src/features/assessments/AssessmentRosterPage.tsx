/** Lists enrolled students and their attempts with separate feedback controls. */
import { useCallback } from "react";
import { Link, useParams } from "react-router";
import { roster } from "./assessmentApi";
import { dateLabel } from "./assessment";
import { courseModulesPath } from "../learningContent/learningContent";
import { useAssessmentResource } from "./useAssessmentResource";
import AssessmentScore from "./AssessmentScore";
import AssessmentFeedbackForm from "./AssessmentFeedbackForm";

import "../../styles/Modules/CourseModules.css";
import "./assessments.css";
export default function AssessmentRosterPage() {
  const id = Number(useParams().assessmentId);
  const load = useCallback(() => roster(id), [id]);
  const { data, error, refresh } = useAssessmentResource(`roster:${id}`, load);
  return (
    <main className="assessment-page">
      {error ? (
        <p role="alert">{error}</p>
      ) : !data ? (
        <p role="status">Loading student results…</p>
      ) : (
        <>
          <Link
            className="learning-back"
            to={`${courseModulesPath(data.assessment.courseId)}?view=teacher`}
          >
            ← Back to Teacher View
          </Link>
          <h1>{data.assessment.title}</h1>
          <p>
            Student results · {data.students.filter((s) => s.completed).length}/
            {data.students.length} students submitted
          </p>
          <button
            type="button"
            className="learning-button learning-button--secondary"
            onClick={refresh}
          >
            Refresh results
          </button>
          {data.students.map((student) => (
            <section className="m4-card" key={student.id}>
              <h2>{student.name}</h2>
              <p>{student.email}</p>
              <span className="assessment-state">
                {student.inProgress
                  ? "In progress"
                  : student.completed
                    ? "Submitted"
                    : "Not started"}
              </span>
              <p>{student.attemptsRemaining} attempts left</p>
              {student.attempts.map((attempt, index) => (
                <details key={attempt.attemptId}>
                  <summary>
                    Attempt {index + 1} ·{" "}
                    {attempt.status === "SUBMITTED"
                      ? dateLabel(attempt.submittedAt!)
                      : "In progress"}
                  </summary>
                  {attempt.status === "SUBMITTED" ? (
                    <>
                      <p>
                        <AssessmentScore
                          score={{
                            earnedPoints: attempt.earnedPoints ?? 0,
                            totalPoints: attempt.totalPoints,
                          }}
                        />
                      </p>
                      <AssessmentFeedbackForm
                        attempt={attempt}
                        student={student}
                        id={id}
                      />
                    </>
                  ) : (
                    <p>Started {dateLabel(attempt.startedAt)}</p>
                  )}
                </details>
              ))}
            </section>
          ))}
          {!data.students.length && <p>No students are enrolled yet.</p>}
        </>
      )}
    </main>
  );
}
