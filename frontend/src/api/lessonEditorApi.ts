/** @file Loads and saves authorized lesson drafts through Spring. */
import api from "./axios";
import type { Lesson } from "../interfaces/Lessons/Lesson";
import type { ModuleEditorContext } from "../interfaces/Modules/ModuleEditorContext";
import type { LessonEditorResponse } from "../interfaces/Lessons/LessonEditorResponse";

/** Loads both snapshots and the version; Spring verifies teacher ownership/admin access. */
export async function getLessonEditor(courseId: number, lessonId: string, signal?: AbortSignal) {
  return (await api.get<LessonEditorResponse>(
    `/v1/module3/courses/${courseId}/lessons/${encodeURIComponent(lessonId)}/editor`, { signal },
  )).data;
}

/** Sends only editable content; identifiers and audit values are not part of this object. */
function lessonContent(lesson: Lesson): Omit<Lesson, "id" | "moduleId"> {
  return {
    name: lesson.name, learningObjectives: lesson.learningObjectives, description: lesson.description,
    ...(lesson.videoUrl ? { videoUrl: lesson.videoUrl } : {}),
    ...(lesson.realWorldExample ? { realWorldExample: lesson.realWorldExample } : {}),
    ...(lesson.implementation ? { implementation: lesson.implementation } : {}),
    ...(lesson.practiceActivity ? { practiceActivity: lesson.practiceActivity } : {}),
    ...(lesson.practiceSolution ? { practiceSolution: lesson.practiceSolution } : {}),
    ...(lesson.practiceQuestions?.length ? { practiceQuestions: lesson.practiceQuestions } : {}),
  };
}

/** Creates a record using a server-generated lesson ID and automatic creation audit fields. */
export async function createDatabaseLesson(courseId: number, moduleId: string, lesson: Lesson, publish: boolean) {
  return (await api.post<LessonEditorResponse>(
    `/v1/module3/courses/${courseId}/modules/${encodeURIComponent(moduleId)}/lessons`,
    { content: lessonContent(lesson), publish },
  )).data;
}

/** Saves with the originally loaded version and lets Spring fill modification audit values. */
export async function saveDatabaseLesson(courseId: number, lesson: Lesson, version: number, publish: boolean) {
  return (await api.put<LessonEditorResponse>(
    `/v1/module3/courses/${courseId}/lessons/${encodeURIComponent(lesson.id)}`,
    { content: lessonContent(lesson), version, publish },
  )).data;
}

/** Loads just one module name and permission context for a new lesson. */
export async function getModuleEditorContext(courseId: number, moduleId: string, signal?: AbortSignal) {
  return (await api.get<ModuleEditorContext>(`/v1/module3/courses/${courseId}/modules/${moduleId}/editor`, { signal })).data;
}
