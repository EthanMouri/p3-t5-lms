/**
 * @file Defines the lesson data shared by the lesson page and its components.
 * This describes the frontend's data shape; it does not create a database.
 */

import type { LessonContent } from "./LessonContent";
import type { CourseModuleId } from "../Modules/CourseModule";
import type { LessonPracticeQuestion } from "./LessonPracticeQuestion";

/** Required lesson content and optional learning material. */
export type Lesson = {
  /** Lesson document ID, also used by its module's ordered content references. */
  id: string;
  /** The containing course module; its courseId identifies the course. */
  moduleId: CourseModuleId;
  name: string;
  learningObjectives: string[];
  description: LessonContent;
  videoUrl?: string;
  realWorldExample?: LessonContent;
  implementation?: LessonContent;
  practiceActivity?: LessonContent;
  practiceSolution?: LessonContent;
  practiceQuestions?: LessonPracticeQuestion[];
};
