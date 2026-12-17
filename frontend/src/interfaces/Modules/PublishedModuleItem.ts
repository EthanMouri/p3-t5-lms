/** @file Describes one published content link returned by Spring. */
/** The matching content ID is populated; titles are separate from record identity. */
export interface PublishedModuleItem {
  id: string;
  moduleId: string;
  kind: "lesson" | "assessment";
  lessonId: string | null;
  assessmentId: number | null;
  position: number;
  title: string;
  status?: "Draft" | "Published" | "Draft changes" | "";
}
