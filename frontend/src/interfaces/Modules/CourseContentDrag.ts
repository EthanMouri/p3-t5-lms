/** @file Identifies a dragged module or a stable SQL content row. */
/** Lessons and assessments keep stable identities when moved between modules. */
export type CourseContentDrag =
  | { kind: "module"; moduleId: string }
  | { kind: "item"; moduleId: string; itemId: string; lessonId?: string; assessmentId?: number };
