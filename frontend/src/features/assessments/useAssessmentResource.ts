/** Loads one route/account-scoped resource and ignores responses from a page that was left. */
import { useEffect, useState, useCallback } from "react";
import { useAuth } from "../../hooks/useAuth";
import { getLearningContentErrorMessage } from "../../utils/getLearningContentErrorMessage";
export function useAssessmentResource<T>(key: string, load: () => Promise<T>) {
  const { user } = useAuth();
  const [revision, setRevision] = useState(0);
  const scope = `${user?.userId}:${key}:${revision}`;
  const [result, setResult] = useState<{
    key: string;
    data?: T;
    error?: string;
  }>();
  const refresh = useCallback(() => setRevision((n) => n + 1), []);
  useEffect(() => {
    let active = true;
    load()
      .then((data) => {
        if (active) setResult({ key: scope, data });
      })
      .catch((error) => {
        if (active)
          setResult({
            key: scope,
            error: getLearningContentErrorMessage(error),
          });
      });
    return () => {
      active = false;
    };
  }, [scope, load]);
  const current = result?.key === scope ? result : undefined;
  return {
    data: current?.data,
    error: current?.error,
    refresh,
    loading: !current,
  };
}
/** Used for availability labels only. The server remains authoritative for taking/saving an assessment. */
export function useAssessmentClock() {
  const [now, setNow] = useState(Date.now);
  useEffect(() => {
    const id = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(id);
  }, []);
  return now;
}
