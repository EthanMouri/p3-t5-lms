/** Edits one assessment-owned question and its choices directly in the page. */
import { LuPlus, LuTrash2 } from "react-icons/lu";
import type { BankQuestion } from "./assessment";
type Props = {
  question: BankQuestion;
  number: number;
  bank?: boolean;
  onChange: (value: BankQuestion) => void;
  onDelete: () => void;
};
export default function AssessmentQuestionEditor({
  question,
  number,
  bank = false,
  onChange,
  onDelete,
}: Props) {
  /** Choice UUIDs stay distinct even when labels repeat; deleting the key selects a remaining choice. */
  function removeChoice(id: string) {
    const options = question.options.filter((o) => o.id !== id);
    onChange({
      ...question,
      options,
      correctOptionId:
        question.correctOptionId === id
          ? options[0].id
          : question.correctOptionId,
    });
  }
  return (
    <article className="assessment-question-editor m4-card">
      <header>
        <h3>
          {bank ? "Bank question" : "Question"} {number}
        </h3>
        <button
          type="button"
          className="learning-button learning-button--danger learning-button--small"
          onClick={onDelete}
        >
          <LuTrash2 aria-hidden="true" />
          Delete question
        </button>
      </header>
      <label>
        Question text
        <textarea
          autoFocus={!question.prompt}
          maxLength={1000}
          rows={3}
          value={question.prompt}
          onChange={(e) => onChange({ ...question, prompt: e.target.value })}
        />
      </label>
      <p className="assessment-editor-note">
        Choose the circle beside the correct answer.
      </p>
      <div className="question-options">
        {question.options.map((option, index) => (
          <div className="assessment-edit-choice" key={option.id}>
            <input
              type="radio"
              name={`correct-${question.id}`}
              aria-label={`Correct answer ${index + 1} for ${bank ? "bank " : ""}question ${number}`}
              checked={question.correctOptionId === option.id}
              onChange={() =>
                onChange({ ...question, correctOptionId: option.id })
              }
            />
            <input
              aria-label={`Answer ${index + 1} for ${bank ? "bank " : ""}question ${number}`}
              maxLength={500}
              value={option.label}
              placeholder={`Answer choice ${index + 1}`}
              onChange={(e) =>
                onChange({
                  ...question,
                  options: question.options.map((o) =>
                    o.id === option.id ? { ...o, label: e.target.value } : o,
                  ),
                })
              }
            />
            <button
              type="button"
              className="learning-button learning-button--danger learning-button--small"
              disabled={question.options.length <= 2}
              aria-label={`Delete answer ${index + 1} for ${bank ? "bank " : ""}question ${number}`}
              onClick={() => removeChoice(option.id)}
            >
              <LuTrash2 aria-hidden="true" />
            </button>
          </div>
        ))}
      </div>
      <button
        type="button"
        className="learning-button learning-button--secondary learning-button--small"
        onClick={() =>
          onChange({
            ...question,
            options: [
              ...question.options,
              { id: crypto.randomUUID(), label: "" },
            ],
          })
        }
      >
        <LuPlus aria-hidden="true" />
        Add answer choice
      </button>
    </article>
  );
}
