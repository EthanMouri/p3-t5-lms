/** Displays an ordered list of regular or bank questions without hiding an editor elsewhere. */
import { LuPlus } from "react-icons/lu";
import type { BankQuestion } from "./assessment";
import AssessmentQuestionEditor from "./AssessmentQuestionEditor";
type Props = {
  questions: BankQuestion[];
  bank?: boolean;
  onChange: (questions: BankQuestion[]) => void;
};
export default function AssessmentQuestionListEditor({
  questions,
  bank = false,
  onChange,
}: Props) {
  /** IDs are temporary draft identities until Spring validates ownership and allocates persisted UUIDs. */
  function add() {
    const options = [
      { id: crypto.randomUUID(), label: "" },
      { id: crypto.randomUUID(), label: "" },
    ];
    onChange([
      ...questions,
      {
        id: crypto.randomUUID(),
        prompt: "",
        options,
        correctOptionId: options[0].id,
      },
    ]);
  }
  function move(index: number, direction: number) {
    const next = [...questions];
    const [q] = next.splice(index, 1);
    next.splice(index + direction, 0, q);
    onChange(next);
  }
  return (
    <section
      className="assessment-question-list"
      aria-label={bank ? "Question bank questions" : "Regular questions"}
    >
      {questions.map((q, index) => (
        <div key={q.id}>
          <AssessmentQuestionEditor
            question={q}
            number={index + 1}
            bank={bank}
            onChange={(value) =>
              onChange(questions.map((old) => (old.id === q.id ? value : old)))
            }
            onDelete={() =>
              onChange(questions.filter((old) => old.id !== q.id))
            }
          />
          {!bank && (
            <div className="assessment-question-order">
              <button
                type="button"
                className="learning-button learning-button--secondary learning-button--small"
                disabled={index === 0}
                onClick={() => move(index, -1)}
              >
                Move question up
              </button>
              <button
                type="button"
                className="learning-button learning-button--secondary learning-button--small"
                disabled={index === questions.length - 1}
                onClick={() => move(index, 1)}
              >
                Move question down
              </button>
            </div>
          )}
        </div>
      ))}
      <button
        type="button"
        className="learning-button learning-button--create"
        onClick={add}
      >
        <LuPlus aria-hidden="true" />
        {bank ? "New bank question" : "New question"}
      </button>
    </section>
  );
}
