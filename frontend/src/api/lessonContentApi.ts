/** @file Loads real module lists and published lessons using the existing login cookie. */
import api from "./axios";
import type { CourseModulesResponse } from "../interfaces/Modules/CourseModulesResponse";
import type { PublishedLessonResponse } from "../interfaces/Lessons/PublishedLessonResponse";

/** Loads titles and ordered references; full lesson bodies are fetched when opened. */
export async function getPublishedCourseModules(courseId: number, signal?: AbortSignal, editing = false) {
  const response = await api.get<CourseModulesResponse>(
    `/v1/module3/courses/${courseId}/modules`, { signal, params: editing ? { editing: true } : undefined },
  );
  return response.data;
}

/** Loads one published snapshot; the backend checks course access and membership. */
export async function getPublishedLesson(courseId: number, lessonId: string, signal?: AbortSignal) {
  const response = await api.get<PublishedLessonResponse>(
    `/v1/module3/courses/${courseId}/lessons/${encodeURIComponent(lessonId)}`, { signal },
  );
  return response.data;
}
