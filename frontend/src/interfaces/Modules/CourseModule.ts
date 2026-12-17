/** @file Defines named course folders and references to their ordered content. */

/** Accepts existing numeric lesson-module IDs and the assessment feature's string module IDs. */
export type CourseModuleId = string | number;

/** References to the owning features' documents, in display order. */
export type CourseModuleItem =
  | { kind: "lesson"; lessonId: string }
  | { kind: "assessment"; assessmentId: number };

/**
 * A named module inside one course, without a description or lesson-style body.
 * New modules may be empty. Deletion is allowed only when items.length is zero.
 * The items array is the display order, including future assessments.
 */
export type CourseModule = {
  id: CourseModuleId;
  courseId: number;
  name: string;
  /** Zero-based module position within the course. */
  position: number;
  items: CourseModuleItem[];
};
