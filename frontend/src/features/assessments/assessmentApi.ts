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
export class ReferencePendingError extends Error {
  constructor() { super("Assessment saved, but its module link is still synchronizing. Refresh shortly; do not create it again."); }
}
type ReferenceState = {version:number; linked:boolean; moduleId:string|null};
const referenceState = async (course:number,id:number) =>
  (await api.get<ReferenceState>(`/v1/courses/${course}/modules/assessment-reference/${id}`)).data;
async function waitForReference(course:number,id:number,version:number,linked:boolean,module?:string) {
  for(let round=0;round<2;round++){
    for(let i=0;i<12;i++){
      try {
        const state=await referenceState(course,id);
        if(state.version>=version && state.linked===linked && (!linked || state.moduleId===module))return;
      }catch { /* Downstream delivery may still be pending. */ }
      await new Promise(resolve=>setTimeout(resolve,500));
    }
    if(round===0) {
      try {await api.post(`${base}/${id}/reference-retry`);}catch { /* Report pending if replay cannot be sent. */ }
    }
  }
  throw new ReferencePendingError();
}
export const saveAssessment = async (
  course: number,
  module: string,
  id: number | undefined,
  input: AssessmentSave,
) => {
  const result=(id
    ? await api.put<AssessmentSummary>(`${base}/${id}`, input)
    : await api.post<AssessmentSummary>(
        `${base}/courses/${course}/modules/${module}`, input)).data;
  if(!id) await waitForReference(course,result.id,result.version,true,module);
  return result;
};
export const deleteAssessment = async (course:number,id: number) => {
  const previous=await referenceState(course,id);
  await api.delete(`${base}/${id}`);
  await waitForReference(course,id,previous.version+1,false);
};
export const moveAssessment = async (
  course:number,id: number,
  sourceModuleId: string,
  targetModuleId: string,
  targetIndex?: number,
) => {
  const previous=await referenceState(course,id);
  await api.put(`${base}/${id}/location`, {
    sourceModuleId,
    targetModuleId,
    targetIndex: targetIndex ?? null,
  });
  await waitForReference(course,id,previous.version+1,true,targetModuleId);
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
export interface EnrollmentStatus {
  enrollmentId: string;
  enrollmentStatus: "PENDING" | "CONFIRMED" | "REJECTED" | "COMPLETED";
  rejectionReason?: string | null;
}
export const enrollmentStatus = async (course: number) =>
  (await api.get<EnrollmentStatus>(`/v1/courses/${course}/enrollments/me`)).data;
export const enroll = async (course: number): Promise<EnrollmentStatus> => {
  let status: EnrollmentStatus;
  try {
    status = (await api.post<EnrollmentStatus>(`/v1/courses/${course}/enrollments`)).data;
  } catch (error) {
    if ((error as {response?: {status?: number}}).response?.status !== 409) throw error;
    status = await enrollmentStatus(course);
  }
  for (let i = 0; i < 65 && status.enrollmentStatus === "PENDING"; i++) {
    await new Promise(resolve => setTimeout(resolve, 1000));
    status = await enrollmentStatus(course);
  }
  return status;
};
export const draftQuestions = async (id: number, lessonId: string, count: number) =>
  (await api.post<EditorData>(`${base}/${id}/questions/ai-draft`, {lessonId, count})).data;
