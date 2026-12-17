/** A shared read-only/editable question list; correct answers never reach this component. */
import { useId } from "react";
import type { Answers, Question } from "./assessment";
export default function AssessmentQuestions({
  questions,
  answers = {},
  disabled = false,
  onAnswer,
}: {
  questions: Question[];
  answers?: Answers;
  disabled?: boolean;
  onAnswer?: (id: string, option: string) => void;
}) {
  const group = useId();
  return (
    <>
      {questions.map((q, index) => (
        <section className="m4-card" key={q.id}>
          <fieldset disabled={disabled || !onAnswer}>
            <legend>
              {index + 1}. {q.prompt}
            </legend>
            <div className="question-options">
              {q.options.map((o) => (
                <label className="m4-option" key={o.id}>
                  <input
                    type="radio"
                    name={`${group}-${q.id}`}
                    checked={answers[q.id] === o.id}
                    onChange={() => onAnswer?.(q.id, o.id)}
                  />
                  {o.label}
                </label>
              ))}
            </div>
          </fieldset>
        </section>
      ))}
    </>
  );
}
