/** Cookie-authenticated requests; the server derives the user and verifies course ownership. */
import api from "../../api/axios";
import type {
  Answers,
  Attempt,
  AssessmentSummary,
  AssessmentDetail,
  EditorData,
  AssessmentSave,
  Roster,
  Question,
} from "./assessment";
const base = "/v1/assessments";
export const detail = async (id: number) =>
  (await api.get<AssessmentDetail>(`${base}/${id}`)).data;
export const preview = async (id: number) =>
  (
    await api.get<{
      assessment: AssessmentSummary;
      questions: Question[];
      randomized: boolean;
    }>(`${base}/${id}/preview`)
  ).data;
export const editor = async (course: number, module: string, id?: number) =>
  (
    await api.get<EditorData>(
      id
        ? `${base}/${id}/editor`
        : `${base}/courses/${course}/modules/${module}/editor`,
    )
  ).data;
export const saveAssessment = async (
  course: number,
  module: string,
  id: number | undefined,
  input: AssessmentSave,
) =>
  (id
    ? await api.put<AssessmentSummary>(`${base}/${id}`, input)
    : await api.post<AssessmentSummary>(
        `${base}/courses/${course}/modules/${module}`,
        input,
      )
  ).data;
export const deleteAssessment = async (id: number) => {
  await api.delete(`${base}/${id}`);
};
export const moveAssessment = async (
  id: number,
  sourceModuleId: string,
  targetModuleId: string,
  targetIndex?: number,
) => {
  await api.put(`${base}/${id}/location`, {
    sourceModuleId,
    targetModuleId,
    targetIndex: targetIndex ?? null,
  });
};
export const start = async (id: number, requestId: string) =>
  (await api.post<Attempt>(`${base}/${id}/attempts`, { requestId })).data;
export const loadAttempt = async (id: number, attempt: string) =>
  (await api.get<Attempt>(`${base}/${id}/attempts/${attempt}`)).data;
export const saveAnswers = async (
  id: number,
  attempt: string,
  answers: Answers,
  revision: number,
) =>
  (
    await api.put<Attempt>(`${base}/${id}/attempts/${attempt}/answers`, {
      answers,
      revision,
    })
  ).data;
export const submit = async (
  id: number,
  attempt: string,
  answers: Answers,
  revision: number,
) =>
  (
    await api.post<Attempt>(`${base}/${id}/attempts/${attempt}/submit`, {
      answers,
      revision,
    })
  ).data;
export const roster = async (id: number) =>
  (await api.get<Roster>(`${base}/${id}/students`)).data;
export const feedback = async (
  id: number,
  studentId: number,
  attemptId: string,
  feedback: string,
) => {
  await api.put(`${base}/${id}/feedback`, { studentId, attemptId, feedback });
};
export const completeLesson = async (
  course: number,
  lesson: string,
  completed: boolean,
) => {
  await api.put(
    `/v1/module3/courses/${course}/lessons/${encodeURIComponent(lesson)}/completion`,
    { completed },
  );
};
export const enroll = async (course: number) => {
  await api.post(`/v1/enrollments/${course}`);
};
