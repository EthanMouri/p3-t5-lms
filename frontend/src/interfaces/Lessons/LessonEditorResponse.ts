/** @file Defines the manager-only draft response and its concurrency version. */
import type { Lesson } from "./Lesson";
/** Audit fields stay on the server; version detects edits made in another tab. */
export interface LessonEditorResponse {
  id: string;
  moduleId: string;
  moduleName: string;
  courseId: number;
  version: number;
  draft: Omit<Lesson, "id" | "moduleId">;
  published: Omit<Lesson, "id" | "moduleId"> | null;
}
