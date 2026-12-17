/** Published mixed content with private progress icons, assessment dates, scores, and teacher roster links. */
import { Link } from "react-router";
import { LuBookOpen, LuClipboardList, LuLayers } from "react-icons/lu";
import type { PublishedCourseModule } from "../../interfaces/Modules/PublishedCourseModule";
import type { AssessmentSummary } from "../../features/assessments/assessment";
import { lessonViewPath } from "../../features/learningContent/learningContent";
import {
  assessmentPath,
  availability,
  previewPath,
  rosterPath,
} from "../../features/assessments/assessment";
import AssessmentStartButton from "../../features/assessments/AssessmentStartButton";
import AssessmentScore from "../../features/assessments/AssessmentScore";
import AssessmentAvailability from "../../features/assessments/AssessmentAvailability";
import ProgressIndicator from "../shared/ProgressIndicator";
import { useAssessmentClock } from "../../features/assessments/useAssessmentResource";
type Props = {
  module: PublishedCourseModule;
  number: number;
  courseId: number;
  assessments?: Record<number, AssessmentSummary>;
  completed?: string[];
  mode?: "student" | "preview" | "teacher";
  offset?: number;
  onComplete?: (id: string, done: boolean) => void;
  pending?: boolean;
};
export default function PublishedCourseModuleCard({
  module,
  number,
  courseId,
  assessments = {},
  completed = [],
  mode = "student",
  offset = 0,
  onComplete,
  pending = false,
}: Props) {
  const now = useAssessmentClock() + offset;
  if (!module.items.length) return null;
  return (
    <section className="learning-module" aria-label={`Module ${module.name}`}>
      <header className="learning-module__header">
        <div className="learning-module__identity">
          <span className="learning-module__symbol">
            <LuLayers aria-hidden="true" />
          </span>
          <div className="learning-module__name">
            <p className="learning-module__number">
              Module {String(number).padStart(2, "0")}
            </p>
            <h2>{module.name}</h2>
          </div>
        </div>
      </header>
      <ol className="learning-module__items">
        {module.items.map((item) => {
          const a =
            item.assessmentId !== null
              ? assessments[item.assessmentId]
              : undefined;
          const window = a ? availability(a, now) : null;
          const done = item.lessonId
            ? mode !== "preview" && completed.includes(item.lessonId)
            : !!a?.completed;
          return (
            <li key={item.id}>
              <div className="learning-content-row">
                <span className="learning-content-row__icon" aria-hidden="true">
                  {item.kind === "lesson" ? (
                    <LuBookOpen />
                  ) : (
                    <LuClipboardList />
                  )}
                </span>
                <div className="learning-content-row__main">
                  {item.lessonId ? (
                    <Link to={lessonViewPath(courseId, item.lessonId)}>
                      {item.title}
                    </Link>
                  ) : a ? (
                    mode === "teacher" ? (
                      <Link to={rosterPath(a.id)}>{item.title}</Link>
                    ) : mode === "preview" ? (
                      <Link to={previewPath(a.id)}>{item.title}</Link>
                    ) : (
                      <AssessmentStartButton
                        assessment={a}
                        disabled={
                          window !== "open" ||
                          (!a.activeAttemptId && a.attemptsRemaining === 0)
                        }
                      />
                    )
                  ) : (
                    <span>{item.title}</span>
                  )}
                  <p className="learning-content-row__meta">{item.kind}</p>
                </div>
                {a && (
                  <div className="assessment-row-state">
                    {mode === "teacher" ? (
                      <Link
                        className="learning-button learning-button--secondary learning-button--small"
                        to={rosterPath(a.id)}
                      >
                        Student results
                      </Link>
                    ) : (
                      <>
                        {a.latestScore && (
                          <Link
                            to={assessmentPath(a.id)}
                            aria-label={`Results for ${a.title}`}
                          >
                            <AssessmentScore score={a.latestScore} />
                          </Link>
                        )}
                        <AssessmentAvailability assessment={a} now={now} />
                      </>
                    )}
                  </div>
                )}
                {item.lessonId ? (
                  <ProgressIndicator
                    state={done ? "complete" : "not-started"}
                    label={
                      done
                        ? mode === "teacher"
                          ? "Mark lesson not taught"
                          : "Mark lesson not complete"
                        : mode === "teacher"
                          ? "Mark lesson taught"
                          : "Mark lesson complete"
                    }
                    disabled={pending}
                    onToggle={
                      mode !== "preview"
                        ? () => onComplete?.(item.lessonId!, !done)
                        : undefined
                    }
                  />
                ) : (
                  <ProgressIndicator
                    state={
                      done
                        ? "complete"
                        : mode !== "teacher" && window === "closed"
                          ? "missed"
                          : "not-started"
                    }
                    label={
                      done
                        ? "Assessment completed"
                        : mode !== "teacher" && window === "closed"
                          ? "Assessment closed without a submission"
                          : "Assessment not started"
                    }
                  />
                )}
              </div>
            </li>
          );
        })}
      </ol>
    </section>
  );
}
