import type { CourseCategory } from '../../types';

/**
 * Curriculum module (Module 2).
 *
 * A Curriculum is a structured *program* / learning path: an ordered bundle of
 * existing courses from the backend that together prepare a learner for a
 * role or goal. The module owns the shape, the demo data, and the routes below;
 * the service layer (curriculumService.ts) loads/creates them and resolves the
 * course IDs into full Course objects.
 */

export type CurriculumLevel = 'Beginner' | 'Intermediate' | 'Advanced';

export interface Curriculum {
  id: number;
  title: string;
  description: string;
  category: CourseCategory;
  level: CurriculumLevel;
  /** Ordered class IDs that make up this program. */
  courseIds: number[];
  /** Two colors used to paint the card gradient, matching Course.theme. */
  theme: [string, string];
}

export interface NewCurriculum {
  title: string;
  description: string;
  category: CourseCategory;
  level: CurriculumLevel;
  courseIds: number[];
}

// Route helpers — keeps path strings in one place (mirrors features/assessments/assessment.ts).
export const curriculumPath = '/dashboard/course-paths';
export const curriculumCreatePath = `${curriculumPath}/new`;
export const curriculumDetailPath = (id: number | string) => `${curriculumPath}/${id}`;
