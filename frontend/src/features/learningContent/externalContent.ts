/** @file Adapts assessment references without changing the teammate's editor or grades. */
import { assessmentPath } from "../assessments/assessment";
import type { ExternalModuleItem } from "./learningContent";

/** Provides fixtures only for the temporary module demo; real modules use the Spring API. */
export async function getExternalModuleItems(): Promise<ExternalModuleItem[]> {
  const { demoAssessments } = await import("../assessments/demoQuestions");
  return demoAssessments.map((assessment) => ({
    courseId: assessment.courseId,
    moduleId: assessment.moduleId,
    reference: { kind: "assessment", assessmentId: assessment.id },
    title: assessment.title,
    href: assessmentPath(assessment.id),
  }));
}
