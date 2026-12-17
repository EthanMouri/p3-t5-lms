/** @file Loads one course's learning data and ignores results from an old route. */
import { useCallback, useEffect, useState } from "react";
import { loadCourseContent } from "./learningContentService";
import type { CourseContent, LearningActor } from "./learningContent";

/** Keeps loading, failures, and refreshing out of the page markup. */
export function useCourseContent(
  actor: LearningActor,
  courseId: number,
  routeKey = "",
) {
  const key = `${actor.role}:${actor.id}:${courseId}:${routeKey}`;
  const [result, setResult] = useState<{
    key: string;
    data?: CourseContent;
    error?: string;
  }>();
  const refresh = useCallback(async () => {
    const data = await loadCourseContent(actor, courseId);
    setResult({ key, data });
  }, [actor, courseId, key]);
  useEffect(() => {
    let active = true;
    loadCourseContent(actor, courseId)
      .then((data) => {
        if (active) setResult({ key, data });
      })
      .catch((failure) => {
        if (active)
          setResult({
            key,
            error:
              failure instanceof Error
                ? failure.message
                : "Could not load course content.",
          });
      });
    return () => {
      active = false;
    };
  }, [actor, courseId, key]);
  return {
    data: result?.key === key ? result.data : undefined,
    error: result?.key === key ? result.error : undefined,
    refresh,
  };
}
