/** @file Defines one published lesson response, separate from its editable draft. */
import type { Lesson } from "./Lesson";
/** SQL provides identity/location; MongoDB provides the rich content fields. */
export interface PublishedLessonResponse {
  completed: boolean;
  canManage: boolean;
  id: string;
  moduleId: string;
  courseId: number;
  content: Omit<Lesson, "id" | "moduleId">;
}
