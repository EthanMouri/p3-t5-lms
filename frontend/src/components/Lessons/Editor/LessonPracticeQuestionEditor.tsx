/** @file Edits one ungraded question and its unlimited set of answer choices. */
import type { LessonPracticeQuestion } from "../../../interfaces/Lessons/LessonPracticeQuestion";
type Props = {
  question: LessonPracticeQuestion;
  number: number;
  onChange: (question: LessonPracticeQuestion) => void;
  onRemove: () => void;
};
/** Preserves choice IDs while editing and prevents removal below two choices. */
export default function LessonPracticeQuestionEditor({
  question,
  number,
  onChange,
  onRemove,
}: Props) {
  /** Updates the option list while keeping the required two-choice tuple. */
  function setOptions(options: LessonPracticeQuestion["options"][number][]) {
    const [first, second, ...rest] = options;
    if (!first || !second) return;
    onChange({
      ...question,
      options: [first, second, ...rest],
      correctOptionId: options.some(
        (option) => option.id === question.correctOptionId,
      )
        ? question.correctOptionId
        : "",
    });
  }
  return (
    <fieldset className="lesson-question-editor">
      <legend>Question {number}</legend>
      <label className="lesson-form__field">
        Question text
        <textarea
          value={question.prompt}
          onChange={(event) =>
            onChange({ ...question, prompt: event.target.value })
          }
        />
      </label>
      <p>Select the circle beside the correct answer.</p>
      {question.options.map((option, index) => (
        <div className="lesson-question-editor__choice" key={option.id}>
          <input
            type="radio"
            name={`correct-${question.id}`}
            aria-label={`Mark choice ${index + 1} correct for question ${number}`}
            checked={question.correctOptionId === option.id}
            onChange={() =>
              onChange({ ...question, correctOptionId: option.id })
            }
          />
          <input
            aria-label={`Question ${number}, choice ${index + 1}`}
            value={option.text}
            onChange={(event) =>
              setOptions(
                question.options.map((entry) =>
                  entry.id === option.id
                    ? { ...entry, text: event.target.value }
                    : entry,
                ),
              )
            }
          />
          <button
            type="button"
            className="learning-button learning-button--danger learning-button--small"
            disabled={question.options.length <= 2}
            aria-label={`Remove choice ${index + 1} from question ${number}`}
            onClick={() =>
              setOptions(
                question.options.filter((entry) => entry.id !== option.id),
              )
            }
          >
            Remove
          </button>
        </div>
      ))}
      <div className="lesson-form__actions">
        <button
          className="learning-button learning-button--create learning-button--small"
          type="button"
          onClick={() =>
            setOptions([
              ...question.options,
              { id: crypto.randomUUID(), text: "" },
            ])
          }
        >
          Add choice
        </button>
        <button
          className="learning-button learning-button--danger learning-button--small"
          type="button"
          onClick={onRemove}
        >
          Remove question {number}
        </button>
      </div>
    </fieldset>
  );
}
