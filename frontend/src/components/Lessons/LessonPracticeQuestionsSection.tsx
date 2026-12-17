/**
 * @file Displays optional, ungraded lesson practice questions one at a time.
 * Remembers attempted choices only in React state for the current lesson visit.
 */

import { useId, useState } from "react";
import {
  LuCheck,
  LuChevronLeft,
  LuChevronRight,
  LuListChecks,
  LuX,
} from "react-icons/lu";
import type { LessonPracticeQuestion } from "../../interfaces/Lessons/LessonPracticeQuestion";
import CollapsibleLessonSection from "./CollapsibleLessonSection";
import "../../styles/Lessons/LessonPracticeQuestions.css";

/** The optional practice questions supplied by the lesson. */
type LessonPracticeQuestionsSectionProps = {
  questions?: LessonPracticeQuestion[];
};

/** Maps each question ID to the option IDs the student has tried during this visit. */
type AttemptedChoices = Record<string, string[]>;

/**
 * Displays a collapsed practice section when at least one question exists.
 * Navigation wraps in both directions. Every attempted option keeps its feedback.
 * Circular markers separate choices; navigation arrows center beside the options.
 * LessonPage gives LessonView a new key on navigation to reset this local state.
 */
export default function LessonPracticeQuestionsSection({
  questions,
}: LessonPracticeQuestionsSectionProps) {
  const [questionIndex, setQuestionIndex] = useState(0);
  const [attemptedChoices, setAttemptedChoices] = useState<AttemptedChoices>(
    {},
  );
  const headingId = useId();

  // Hooks stay above this return so they run in the same order on every render.
  if (!questions?.length) return null;

  const questionCount = questions.length;
  const activeIndex = questionIndex % questionCount;
  const question = questions[activeIndex];
  const triedOptions = attemptedChoices[question.id] ?? [];
  const foundCorrectAnswer = triedOptions.includes(question.correctOptionId);
  const showArrows = questionCount > 1;

  /** Moves one question in either direction and loops at the ends. */
  function moveQuestion(direction: -1 | 1) {
    setQuestionIndex(
      (current) => (current + direction + questionCount) % questionCount,
    );
  }

  /** Remembers a choice without clearing any earlier attempt or writing to storage. */
  function chooseOption(optionId: string) {
    setAttemptedChoices((current) => {
      const tried = current[question.id] ?? [];
      if (tried.includes(optionId)) return current;
      return { ...current, [question.id]: [...tried, optionId] };
    });
  }

  return (
    <CollapsibleLessonSection
      title="Practice questions"
      icon={<LuListChecks />}
    >
      <div className="lesson-practice">
        <p
          className="lesson-practice__counter"
          aria-live="polite"
          aria-atomic="true"
        >
          Question {activeIndex + 1} of {questionCount}
        </p>

        <section
          className="lesson-practice__question"
          aria-labelledby={headingId}
        >
          <h3 className="lesson-practice__prompt" id={headingId}>
            {activeIndex + 1}. {question.prompt}
          </h3>

          {/* Only the options sit between the arrows, so their height sets the center. */}
          <div
            className={`lesson-practice__carousel${showArrows ? " lesson-practice__carousel--multiple" : ""}`}
          >
            {showArrows && (
              <button
                type="button"
                className="lesson-practice__arrow"
                aria-label="Previous practice question"
                onClick={() => moveQuestion(-1)}
              >
                <LuChevronLeft aria-hidden="true" />
              </button>
            )}

            <ul className="lesson-practice__options">
              {question.options.map((option) => {
                const attempted = triedOptions.includes(option.id);
                const isCorrect = option.id === question.correctOptionId;
                const resultClass = attempted
                  ? isCorrect
                    ? " is-correct"
                    : " is-incorrect"
                  : "";

                return (
                  <li key={`${question.id}-${option.id}`}>
                    <button
                      type="button"
                      className={`lesson-practice__option${resultClass}`}
                      onClick={() => chooseOption(option.id)}
                    >
                      <span
                        className="lesson-practice__option-marker"
                        aria-hidden="true"
                      />
                      <span className="lesson-practice__option-text">
                        {option.text}
                      </span>
                      {attempted && (
                        <span className="lesson-practice__result">
                          {isCorrect ? (
                            <LuCheck aria-hidden="true" />
                          ) : (
                            <LuX aria-hidden="true" />
                          )}
                          <span>{isCorrect ? "Correct" : "Incorrect"}</span>
                        </span>
                      )}
                    </button>
                  </li>
                );
              })}
            </ul>

            {showArrows && (
              <button
                type="button"
                className="lesson-practice__arrow"
                aria-label="Next practice question"
                onClick={() => moveQuestion(1)}
              >
                <LuChevronRight aria-hidden="true" />
              </button>
            )}
          </div>

          <p
            className={`lesson-practice__feedback${foundCorrectAnswer ? " lesson-practice__feedback--correct" : ""}`}
            role="status"
            aria-atomic="true"
          >
            {foundCorrectAnswer
              ? "You found the correct answer."
              : triedOptions.length > 0
                ? "That option is incorrect. Try another answer."
                : "Select an answer to check it. You can try more than one option."}
          </p>
        </section>
      </div>
    </CollapsibleLessonSection>
  );
}
