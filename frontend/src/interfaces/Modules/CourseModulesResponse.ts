/** @file Defines the response from the real course-modules endpoint. */
import type { PublishedCourseModule } from "./PublishedCourseModule";
/** Course metadata and module links, without loading every full lesson body. */
export interface CourseModulesResponse {
  courseId: number;
  courseTitle: string;
  modules: PublishedCourseModule[];
  canManage: boolean;
  completedLessonIds: string[];
  assessments: Record<number, import("../../features/assessments/assessment").AssessmentSummary>;
  serverNow: string;
  assessmentsAvailable?: boolean;
}
