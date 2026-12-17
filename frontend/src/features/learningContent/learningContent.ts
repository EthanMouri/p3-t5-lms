/** @file Shares module/lesson records, demo actors, and route helpers. */
import type { Role } from "../../types";
import type { Lesson } from "../../interfaces/Lessons/Lesson";
import type {
  CourseModule,
  CourseModuleId,
  CourseModuleItem,
} from "../../interfaces/Modules/CourseModule";

/** A saved draft and a separate student snapshot; saving a draft does not unpublish it. */
export type LessonRecord = {
  courseId: number;
  draft: Lesson;
  published: Lesson | null;
};
/** Explicit demo identity until the identity feature supplies authenticated ownership. */
export type LearningActor = {
  id: number;
  role: Role;
  teachingCourseIds: number[];
};

/** Shared drag state lets a lesson travel between module cards in the same course. */
export type LearningDrag =
  | { kind: "module"; moduleId: CourseModuleId }
  | { kind: "item"; moduleId: CourseModuleId; reference: CourseModuleItem };
/** External features provide their own title and route, retaining ownership of their content. */
export type ExternalModuleItem = {
  courseId: number;
  moduleId: CourseModuleId;
  reference: Exclude<CourseModuleItem, { kind: "lesson" }>;
  title: string;
  href: string;
};
/** Resolved data for a single course's module screen. */
export type CourseContent = {
  courseTitle: string;
  modules: CourseModule[];
  lessons: LessonRecord[];
  externalItems: ExternalModuleItem[];
};

/** Keeps keys unique across lessons and assessments. */
export function moduleItemKey(item: CourseModuleItem): string {
  if (item.kind === "lesson") return `lesson:${item.lessonId}`;
  return `assessment:${item.assessmentId}`;
}
/** Handles the string module IDs already used by the assessment feature. */
export function sameModuleId(
  left: CourseModuleId,
  right: CourseModuleId,
): boolean {
  return String(left) === String(right);
}
/** Limits management to an admin or a demo teacher's assigned courses. */
export function canManageCourse(
  actor: LearningActor,
  courseId: number,
): boolean {
  return (
    actor.role === "admin" ||
    (actor.role === "teacher" && actor.teachingCourseIds.includes(courseId))
  );
}
/** Creates the shared course-content route; authorization is handled separately. */
export function courseModulesPath(courseId: number): string {
  return `/dashboard/courses/${courseId}/modules`;
}
/** Locates a lesson form inside its containing module. */
export function lessonEditorPath(
  courseId: number,
  moduleId: CourseModuleId,
  lessonId?: string,
): string {
  return `${courseModulesPath(courseId)}/${encodeURIComponent(String(moduleId))}/lessons/${lessonId ? `${encodeURIComponent(lessonId)}/edit` : "new"}`;
}
/** Links to a standalone lesson with an explicit course return destination. */
export function lessonViewPath(
  courseId: number,
  lessonId: string,
): string {
  return `/dashboard/courses/${courseId}/lessons/${encodeURIComponent(lessonId)}`;
}
