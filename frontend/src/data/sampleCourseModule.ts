/** @file Shows how a named course module references a lesson without copying its content. */

import type { CourseModule } from "../interfaces/Modules/CourseModule";
import { sampleLesson } from "./sampleLesson";

/** Data example for the upcoming module controls; it does not modify the course dashboard. */
export const sampleCourseModule: CourseModule = {
  id: sampleLesson.moduleId,
  courseId: 8,
  name: "Java foundations",
  position: 0,
  items: [{ kind: "lesson", lessonId: sampleLesson.id }],
};
