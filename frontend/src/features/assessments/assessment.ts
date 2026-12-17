/** Shared server response types and routes for assessments, never answer keys for students. */
export type Answers = Record<string, string>;
export interface Question {
  id: string;
  prompt: string;
  options: { id: string; label: string }[];
}
export interface BankQuestion extends Question {
  correctOptionId: string;
}
export interface Score {
  earnedPoints: number;
  totalPoints: number;
}
export interface AssessmentSummary {
  id: number;
  courseId: number;
  moduleId: string;
  title: string;
  description: string;
  startAt: string;
  dueAt: string;
  timeLimitMinutes: number | null;
  maxAttempts: number;
  questionCount: number;
  attemptsRemaining: number;
  latestScore: Score | null;
  activeAttemptId: string | null;
  completed: boolean;
  archived: boolean;
  version: number;
  publicationStatus: "Draft" | "Published" | "Draft changes";
}
export interface Attempt {
  attemptId: string;
  assessmentId: number;
  courseId: number;
  moduleId: string;
  title: string;
  description: string;
  status: "IN_PROGRESS" | "SUBMITTED";
  startedAt: string;
  deadlineAt: string;
  submittedAt: string | null;
  serverNow: string;
  revision: number;
  questions: Question[];
  answers: Answers;
  earnedPoints: number | null;
  totalPoints: number;
  feedback: string;
  attemptsRemaining: number;
}
/** Each editor response contains only this assessment's private questions. */
export interface EditorData {
  assessment: AssessmentSummary;
  moduleName: string;
  fixedQuestions: BankQuestion[];
  bankEnabled: boolean;
  bankDrawCount: number;
  bankQuestions: BankQuestion[];
  publicationStatus: string;
  hasPublished: boolean;
}
export interface AssessmentDetail {
  assessment: AssessmentSummary;
  attempts: Attempt[];
}
export interface RosterStudent {
  id: number;
  name: string;
  email: string;
  completed: boolean;
  inProgress: boolean;
  attemptsRemaining: number;
  attempts: Attempt[];
}
export interface Roster {
  assessment: AssessmentSummary;
  students: RosterStudent[];
}
/** A save carries a complete draft; publishing is explicit and never implied by autosave. */
export interface AssessmentSave {
  title: string;
  description: string;
  startAt: string;
  dueAt: string;
  timeLimitMinutes: number | null;
  maxAttempts: number;
  fixedQuestions: BankQuestion[];
  bankEnabled: boolean;
  bankDrawCount: number;
  bankQuestions: BankQuestion[];
  publish: boolean;
  version: number;
}
export const assessmentsPath = "/dashboard/assessments";
export const assessmentPath = (id: number) => `${assessmentsPath}/${id}`;
export const attemptPath = (id: number, attempt: string) =>
  `${assessmentPath(id)}/attempts/${encodeURIComponent(attempt)}`;
export const rosterPath = (id: number) => `${assessmentPath(id)}/students`;
export const previewPath = (id: number) => `${assessmentPath(id)}/preview`;
export const assessmentEditorPath = (
  course: number,
  module: string,
  id?: number,
) =>
  `/dashboard/courses/${course}/modules/${encodeURIComponent(module)}/assessments/${id ? `${id}/edit` : "new"}`;
/** Color bands use the real percentage, not a rounded label. */
export function scoreBand(score: Score) {
  const n = score.totalPoints
    ? (100 * score.earnedPoints) / score.totalPoints
    : 0;
  return n < 65
    ? "red"
    : n < 80
      ? "yellow"
      : n < 90
        ? "light-green"
        : "dark-green";
}
export function formatAssessmentScore(score: Score) {
  return `${score.earnedPoints}/${score.totalPoints} (${(score.totalPoints ? (100 * score.earnedPoints) / score.totalPoints : 0).toLocaleString(undefined, { maximumFractionDigits: 1 })}%)`;
}
export function availability(
  a: Pick<AssessmentSummary, "startAt" | "dueAt">,
  now: number,
) {
  return now < Date.parse(a.startAt)
    ? "future"
    : now >= Date.parse(a.dueAt)
      ? "closed"
      : "open";
}
export const dateLabel = (value: string) =>
  new Date(value).toLocaleString(undefined, {
    dateStyle: "medium",
    timeStyle: "short",
  });
