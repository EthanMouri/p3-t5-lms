/** @file Opens an editor with one context/draft request instead of loading the entire course. */
import { useEffect, useState } from "react";
import { useAuth } from "./useAuth";
import { getLessonEditor, getModuleEditorContext } from "../api/lessonEditorApi";
import type { LessonEditorResponse } from "../interfaces/Lessons/LessonEditorResponse";
import type { ModuleEditorContext } from "../interfaces/Modules/ModuleEditorContext";
import { getLearningContentErrorMessage } from "../utils/getLearningContentErrorMessage";

/** Ignores obsolete responses and never reuses another account's draft. */
export function useLessonEditor(courseId: number, lessonId: string | undefined, moduleId: string | undefined) {
  const { user, loading: authLoading } = useAuth(); const userId = user?.userId;
  const key = `${userId}:${user?.role}:${courseId}:${moduleId}:${lessonId}`;
  const [result, setResult] = useState<{ key: string; data?: LessonEditorResponse; module?: ModuleEditorContext; error?: string }>();
  useEffect(() => {
    if (authLoading || !userId || !moduleId || !Number.isInteger(courseId) || courseId < 1) return;
    const request = new AbortController();
    const work = lessonId ? getLessonEditor(courseId, lessonId, request.signal).then((data) => ({ data,
      module: { courseId: data.courseId, moduleId: data.moduleId, moduleName: data.moduleName } })) :
      getModuleEditorContext(courseId, moduleId, request.signal).then((module) => ({ module }));
    work.then((loaded) => { if (!request.signal.aborted) setResult({ key, ...loaded }); })
      .catch((error: unknown) => { if (!request.signal.aborted) setResult({ key, error: getLearningContentErrorMessage(error) }); });
    return () => request.abort();
  }, [authLoading, userId, courseId, lessonId, moduleId, key]);
  const current = result?.key === key ? result : undefined;
  return { data: current?.data, module: current?.module, error: current?.error,
    loading: authLoading || (!!userId && !!moduleId && !current) };
}
