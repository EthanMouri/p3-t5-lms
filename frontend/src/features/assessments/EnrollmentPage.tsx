/** Reuses course cards for real enrollment and module navigation. */
import { useCallback, useState } from "react";
import { Link } from "react-router";
import { getCourseCatalog, getCourses } from "../../services/courseService";
import { courseModulesPath } from "../learningContent/learningContent";
import { useAssessmentResource } from "./useAssessmentResource";
import { enroll } from "./assessmentApi";
import { getLearningContentErrorMessage } from "../../utils/getLearningContentErrorMessage";
import "./assessments.css";
export default function EnrollmentPage() {
  const load = useCallback(
    async () => ({
      catalog: await getCourseCatalog(),
      enrolled: await getCourses(),
    }),
    [],
  );
  const { data, error, refresh } = useAssessmentResource("enrollment", load);
  const [pending, setPending] = useState<number>();
  const [message, setMessage] = useState("");
  async function join(id: number) {
    setPending(id);
    try {
      setMessage("Enrollment pending course validation…");
      const result = await enroll(id);
      setMessage(result.enrollmentStatus === "CONFIRMED" || result.enrollmentStatus === "COMPLETED"
        ? "Enrollment confirmed." : result.enrollmentStatus === "REJECTED"
        ? `Enrollment rejected: ${result.rejectionReason ?? "Course unavailable"}.`
        : "Enrollment is still pending. Select Enroll again to check its status.");
      refresh();
    } catch (e) {
      setMessage(getLearningContentErrorMessage(e));
    } finally {
      setPending(undefined);
    }
  }
  return (
    <section className="m4-page">
      <h1>Enrollment</h1>
      <p role="status">{message}</p>
      {error ? (
        <p role="alert">{error}</p>
      ) : !data ? (
        <p role="status">Loading courses…</p>
      ) : (
        <ul className="m4-list">
          {data.catalog.map((c) => (
            <li className="m4-card m4-row" key={c.id}>
              <div>
                <h2>{c.title}</h2>
                <p>
                  {c.instructor} · {c.lessons} lessons
                </p>
              </div>
              <div className="assessment-actions">
                <Link
                  className="btn btn-outline"
                  to={courseModulesPath(c.id)}
                >
                  Course details
                </Link>
                {data.enrolled.some((e) => e.id === c.id) ? (
                  <span className="assessment-enrolled">✓ Enrolled</span>
                ) : (
                  <button
                    className="btn btn-dark"
                    disabled={!c.isActive || pending !== undefined}
                    onClick={() => void join(c.id)}
                  >
                    {pending === c.id
                      ? "Enrolling…"
                      : c.isActive
                        ? "Enroll"
                        : "Enrollment closed"}
                  </button>
                )}
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
