/** Resumes one saved attempt. Answers are sent in order, with server revisions preventing lost updates. */
import { useEffect, useRef, useState } from "react";
import { Link } from "react-router";
import { loadAttempt, saveAnswers, submit } from "./assessmentApi";
import type { Answers, Attempt } from "./assessment";
import { assessmentPath } from "./assessment";

import AssessmentQuestions from "./AssessmentQuestions";
import AssessmentScore from "./AssessmentScore";
import { formatTimeRemaining } from "./formatTimeRemaining";
import ConfirmationDialog from "../../components/shared/ConfirmationDialog";
import { getLearningContentErrorMessage } from "../../utils/getLearningContentErrorMessage";
import "../../styles/Modules/CourseModules.css";
import "./assessments.css";
export default function AssessmentAttemptForm({
  initial,
}: {
  initial: Attempt;
}) {
  const [attempt, setAttempt] = useState(initial);
  const current = useRef(initial);
  const [answers, setAnswers] = useState<Answers>(initial.answers);
  const local = useRef(initial.answers);
  const queue = useRef<Promise<void>>(Promise.resolve());
  const queued = useRef(0);
  const [saving, setSaving] = useState(false);
  const [pending, setPending] = useState(false);
  const [confirm, setConfirm] = useState(false);
  const [error, setError] = useState("");
  const failed = useRef(false);
  const alive = useRef(true);
  const [clock, setClock] = useState(() => ({
    now: Date.now(),
    offset: Date.parse(initial.serverNow) - Date.now(),
  }));
  const seconds = Math.max(
    0,
    Math.ceil(
      (Date.parse(attempt.deadlineAt) - clock.now - clock.offset) / 1000,
    ),
  );
  const active = attempt.status === "IN_PROGRESS";
  /** Polls never overwrite unsaved choices. They only detect a submitted attempt or update server time. */
  useEffect(() => {
    alive.current = true;
    let polling = false;
    const id = window.setInterval(() => {
      setClock((c) => ({ ...c, now: Date.now() }));
      if (polling || queued.current || current.current.status !== "IN_PROGRESS")
        return;
      polling = true;
      void loadAttempt(initial.assessmentId, initial.attemptId)
        .then((next) => {
          if (!alive.current) return;
          setClock({
            now: Date.now(),
            offset: Date.parse(next.serverNow) - Date.now(),
          });
          if (next.status === "SUBMITTED") {
            current.current = next;
            setAttempt(next);
            local.current = next.answers;
            setAnswers(next.answers);
            setConfirm(false);
          } else if (next.revision !== current.current.revision) {
            failed.current = true;
            setError(
              "This attempt changed in another tab. Reload this page before continuing.",
            );
          }
        })
        .catch(() => {
          /* Saves show connection errors; the timer keeps running while a poll retries. */
        })
        .finally(() => {
          polling = false;
        });
    }, 1000);
    return () => {
      alive.current = false;
      window.clearInterval(id);
    };
  }, [initial.assessmentId, initial.attemptId]);
  /** One queue means a second click always saves after the first acknowledged revision. */
  function answer(question: string, option: string) {
    if (failed.current || !active || pending || seconds === 0) return;
    const next = { ...local.current, [question]: option };
    local.current = next;
    setAnswers(next);
    queued.current++;
    setSaving(true);
    queue.current = queue.current
      .then(async () => {
        if (failed.current) return;
        const a = current.current;
        if (a.status !== "IN_PROGRESS") return;
        try {
          const saved = await saveAnswers(
            a.assessmentId,
            a.attemptId,
            next,
            a.revision,
          );
          current.current = saved;
          if (alive.current) {
            setAttempt(saved);
            setError("");
            if (saved.status === "SUBMITTED") {
              local.current = saved.answers;
              setAnswers(saved.answers);
            }
          }
        } catch (e) {
          failed.current = true;
          if (alive.current)
            setError(
              `${getLearningContentErrorMessage(e)} Your last change was not confirmed. Reload to see the answers saved on the server.`,
            );
        }
      })
      .finally(() => {
        queued.current--;
        if (alive.current) setSaving(queued.current > 0);
      });
  }
  async function finish() {
    setPending(true);
    setError("");
    try {
      await queue.current;
      if (failed.current)
        throw new Error(
          "Reload to recover your saved answers before submitting.",
        );
      const a = current.current;
      const result = await submit(
        a.assessmentId,
        a.attemptId,
        local.current,
        a.revision,
      );
      current.current = result;
      setAttempt(result);
      local.current = result.answers;
      setAnswers(result.answers);
      setConfirm(false);
    } catch (e) {
      setError(getLearningContentErrorMessage(e));
    } finally {
      setPending(false);
    }
  }
  return (
    <>
      <Link className="learning-back" to={assessmentPath(attempt.assessmentId)}>
        ← Back to assessment
      </Link>
      <h1>{attempt.title}</h1>
      <p>{attempt.description}</p>
      {active ? (
        <div
          className={`assessment-timer ${seconds < 60 ? "is-urgent" : ""}`}
          role="status"
        >
          <strong>
            {seconds
              ? formatTimeRemaining(
                  attempt.deadlineAt,
                  clock.now + clock.offset,
                )
              : "Time ended — checking submission…"}
          </strong>
          <span>
            {saving
              ? "Saving answers…"
              : error
                ? "Save needs attention"
                : "Answers saved"}
          </span>
        </div>
      ) : (
        <section className="m4-card">
          <h2>Assessment submitted</h2>
          <AssessmentScore
            score={{
              earnedPoints: attempt.earnedPoints ?? 0,
              totalPoints: attempt.totalPoints,
            }}
          />
          <p>{attempt.attemptsRemaining} attempts left</p>
          {attempt.feedback && (
            <p className="assessment-feedback">
              Teacher feedback: {attempt.feedback}
            </p>
          )}
        </section>
      )}
      {error && (
        <p className="learning-error" role="alert">
          {error}
        </p>
      )}
      <AssessmentQuestions
        questions={attempt.questions}
        answers={answers}
        disabled={!active || pending || seconds === 0 || !!error}
        onAnswer={answer}
      />
      {active && (
        <button
          type="button"
          className="learning-button learning-button--create"
          disabled={pending || saving || seconds === 0 || !!error}
          onClick={() => setConfirm(true)}
        >
          Submit assessment
        </button>
      )}
      {confirm && (
        <ConfirmationDialog
          title="Submit this assessment?"
          description={`${Object.keys(answers).length} of ${attempt.questions.length} questions answered. Unanswered questions earn zero. You cannot change this attempt after submitting.`}
          confirmTone="create"
          confirmLabel="Submit"
          pendingLabel="Submitting…"
          pending={pending}
          error={error}
          onCancel={() => setConfirm(false)}
          onConfirm={() => void finish()}
        />
      )}
    </>
  );
}
