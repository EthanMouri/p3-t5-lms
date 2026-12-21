/** @file Loads course links in published or permission-checked editing mode. */
import { useCallback, useEffect, useState } from "react";
import { useAuth } from "./useAuth";
import { getPublishedCourseModules } from "../api/lessonContentApi";
import type { CourseModulesResponse } from "../interfaces/Modules/CourseModulesResponse";
import { getLearningContentErrorMessage } from "../utils/getLearningContentErrorMessage";

/** Keeps the heading stable during mode changes without reusing another account's data. */
export function usePublishedCourseModules(courseId: number, editing = false) {
  const { user, loading: authLoading } = useAuth();
  const userId = user?.userId;
  const scope = `${userId}:${user?.role}:${courseId}:${editing}`;
  const [revision, setRevision] = useState(0);
  const key = `${scope}:${editing}:${revision}`;
  const refresh = useCallback(() => setRevision((current) => current + 1), []);
  const validCourse = Number.isInteger(courseId) && courseId > 0;
  const [result, setResult] = useState<{
    scope: string;
    key: string;
    data?: CourseModulesResponse;
    offset?: number;
    error?: string;
    errorStatus?:number;
  }>();
  useEffect(() => {
    if (authLoading || !userId || !validCourse) return;
    const request = new AbortController();
    getPublishedCourseModules(courseId, request.signal, editing)
      .then((data) => {
        if (!request.signal.aborted)
          setResult({
            scope,
            key,
            data,
            offset: Date.parse(data.serverNow) - Date.now(),
          });
      })
      .catch((error: unknown) => {
        if (!request.signal.aborted)
          setResult((old) => ({
            scope,
            key,
            data: old?.scope === scope ? old.data : undefined,
            offset: old?.scope === scope ? old.offset : 0,
            error: getLearningContentErrorMessage(error),
            errorStatus: (error as {response?:{status?:number}})?.response?.status,
          }));
      });
    return () => request.abort();
  }, [authLoading, userId, courseId, validCourse, editing, key, scope]);
  /** Updates a private checkmark immediately; a failed save restores its prior value. */
  function patchCompletion(id: string, done: boolean) {
    setResult((old) =>
      old?.scope === scope && old.data
        ? {
            ...old,
            data: {
              ...old.data,
              completedLessonIds: done
                ? [...new Set([...old.data.completedLessonIds, id])]
                : old.data.completedLessonIds.filter((value) => value !== id),
            },
          }
        : old,
    );
  }
  const current = result?.key === key ? result : undefined;
  return {
    refresh,
    patchCompletion,
    offset: result?.scope === scope ? (result.offset ?? 0) : 0,
    data: current?.data ?? (result?.scope === scope ? result.data : undefined),
    errorStatus: current?.errorStatus,
    error: validCourse ? current?.error : "Choose a valid course.",
    refreshing:
      !!userId &&
      validCourse &&
      !current &&
      result?.scope === scope &&
      !!result.data,
    loading:
      authLoading ||
      (!!userId &&
        validCourse &&
        !current &&
        !(result?.scope === scope && result.data)),
  };
}
