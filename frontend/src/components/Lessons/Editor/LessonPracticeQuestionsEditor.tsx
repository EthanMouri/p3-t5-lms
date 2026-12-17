/** @file Adds and removes optional practice questions without saving student answers. */
import type { LessonPracticeQuestion } from "../../../interfaces/Lessons/LessonPracticeQuestion";
import LessonPracticeQuestionEditor from "./LessonPracticeQuestionEditor";
type Props = {
  questions: LessonPracticeQuestion[];
  onChange: (questions: LessonPracticeQuestion[]) => void;
};
/** Keeps question order in the array; student-view numbering follows this order. */
export default function LessonPracticeQuestionsEditor({
  questions,
  onChange,
}: Props) {
  /** Creates two blank choices; the author must choose the correct answer before saving. */
  function addQuestion() {
    onChange([
      ...questions,
      {
        id: crypto.randomUUID(),
        prompt: "",
        options: [
          { id: crypto.randomUUID(), text: "" },
          { id: crypto.randomUUID(), text: "" },
        ],
        correctOptionId: "",
      },
    ]);
  }
  return (
    <div>
      {questions.map((question, index) => (
        <LessonPracticeQuestionEditor
          key={question.id}
          question={question}
          number={index + 1}
          onChange={(updated) =>
            onChange(
              questions.map((entry) =>
                entry.id === updated.id ? updated : entry,
              ),
            )
          }
          onRemove={() =>
            onChange(questions.filter((entry) => entry.id !== question.id))
          }
        />
      ))}
      <button
        type="button"
        className="learning-button learning-button--create learning-button--small"
        onClick={addQuestion}
      >
        Add practice question
      </button>
    </div>
  );
}
