/** @file Loads one published lesson for the current account and route. */
import { useEffect, useState } from "react";
import { useAuth } from "./useAuth";
import { getPublishedLesson } from "../api/lessonContentApi";
import type { Lesson } from "../interfaces/Lessons/Lesson";
import { getLearningContentErrorMessage } from "../utils/getLearningContentErrorMessage";

/** Adds SQL identity/location to the published body expected by LessonView. */
export function usePublishedLesson(courseId: number, lessonId: string | undefined) {
  const { user, loading: authLoading } = useAuth();
  const userId = user?.userId;
  const userRole = user?.role;
  const key = `${userId}:${userRole}:${courseId}:${lessonId}`;
  const validRoute = Number.isInteger(courseId) && courseId > 0 && !!lessonId;
  const [result, setResult] = useState<{ key: string; lesson?: Lesson; completed?: boolean; canManage?: boolean; error?: string }>();
  useEffect(() => {
    if (authLoading || !userId || !lessonId || !validRoute) return;
    const request = new AbortController();
    getPublishedLesson(courseId, lessonId, request.signal)
      .then((response) => {
        if (!request.signal.aborted) {
          const lesson: Lesson = {
            ...response.content, id: response.id, moduleId: response.moduleId,
          };
          setResult({ key, lesson, completed: response.completed, canManage: response.canManage });
        }
      })
      .catch((error: unknown) => {
        if (!request.signal.aborted)
          setResult({ key, error: getLearningContentErrorMessage(error) });
      });
    return () => request.abort();
  }, [authLoading, userId, courseId, lessonId, validRoute, key]);
  const current = result?.key === key ? result : undefined;
  return {
    lesson: current?.lesson,
    completed: current?.completed ?? false,
    canManage: current?.canManage ?? false,
    error: validRoute ? current?.error : "Choose a valid course and lesson.",
    loading: authLoading || (!!userId && validRoute && !current),
  };
}
