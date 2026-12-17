/** @file Provides the standalone lesson page and its return navigation. */

import { Link, useLocation } from "react-router";
import { LuArrowLeft } from "react-icons/lu";
import type { Lesson } from "../../interfaces/Lessons/Lesson";
import LessonView from "../../components/Lessons/LessonView";

/** Lesson data and an explicit return destination supplied by the caller. */
type LessonPageProps = {
  lesson: Lesson;
  backTo?: string;
  backLabel?: string;
};

/**
 * Displays a full-width lesson page with a reliable Back link.
 * Defaults to Home until the course-specific content list is available.
 * Does not use browser history, which might lead outside the application.
 */
export default function LessonPage({
  lesson,
  backTo = "/",
  backLabel = "Back to home",
}: LessonPageProps) {
  // A new navigation entry starts a fresh lesson visit, including practice state.
  const location = useLocation();

  return (
    <main className="lesson-page">
      <nav className="lesson-navigation" aria-label="Lesson navigation">
        <div className="lesson-layout">
          <Link to={backTo} className="lesson-back-link">
            <LuArrowLeft aria-hidden="true" />
            <span>{backLabel}</span>
          </Link>
        </div>
      </nav>
      <LessonView key={location.key} lesson={lesson} />
    </main>
  );
}
