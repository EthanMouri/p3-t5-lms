/** @file Arranges lesson content; each child component handles one display job. */

import {
  LuBookOpen,
  LuCheck,
  LuLightbulb,
  LuPencil,
  LuTarget,
} from "react-icons/lu";
import type { Lesson } from "../../interfaces/Lessons/Lesson";
import LessonReadingSection from "./LessonReadingSection";
import LessonVideoSection from "./LessonVideoSection";
import { hasLessonContent } from "../../utils/Lessons/hasLessonContent";
import LessonImplementationSection from "./LessonImplementationSection";
import LessonPracticeQuestionsSection from "./LessonPracticeQuestionsSection";
import "../../styles/Lessons/LessonPage.css";

/** The lesson supplied by the page or, later, an API response. */
type LessonViewProps = { lesson: Lesson };

/**
 * Displays the title and objectives, followed by collapsed learning sections.
 * Receives data through props; it does not fetch data or save progress.
 */
export default function LessonView({ lesson }: LessonViewProps) {
  return (
    <article className="lesson-view">
      <header className="lesson-banner">
        <div className="lesson-layout">
          <p className="lesson-banner__label">Lesson</p>
          <h1 className="lesson-banner__title">{lesson.name}</h1>
        </div>
      </header>

      <section className="lesson-objectives">
        <div className="lesson-layout">
          <div className="lesson-objectives__heading">
            <span className="lesson-objectives__icon" aria-hidden="true">
              <LuTarget />
            </span>
            <h2>Learning objectives</h2>
          </div>
          <ul className="lesson-objectives__list">
            {lesson.learningObjectives.map((objective, index) => (
              <li
                className="lesson-objectives__item"
                key={`${index}-${objective}`}
              >
                <span className="lesson-objectives__check" aria-hidden="true">
                  <LuCheck />
                </span>
                <span>{objective}</span>
              </li>
            ))}
          </ul>
        </div>
      </section>

      <div className="lesson-layout">
        <div className="lesson-sections">
          <LessonReadingSection
            title="Topic explanation"
            icon={<LuBookOpen />}
            content={lesson.description}
          />
          <LessonVideoSection
            lessonName={lesson.name}
            videoUrl={lesson.videoUrl}
          />
          <LessonReadingSection
            title="Real-world example"
            icon={<LuLightbulb />}
            content={lesson.realWorldExample}
          />

          <LessonImplementationSection implementation={lesson.implementation} />

          <LessonReadingSection
            title="Practice activity"
            icon={<LuPencil />}
            content={lesson.practiceActivity}
          />

          {hasLessonContent(lesson.practiceActivity) && (
            <LessonReadingSection
              title="Practice solution"
              icon={<LuCheck />}
              content={lesson.practiceSolution}
            />
          )}
          <LessonPracticeQuestionsSection
            questions={lesson.practiceQuestions}
          />
        </div>
      </div>
    </article>
  );
}
