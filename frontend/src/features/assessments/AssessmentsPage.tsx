/** Opens authorized courses and their mixed lesson/assessment modules. */
import { useCallback } from "react";
import { Link } from "react-router";
import {
  getCourseCatalog,
  getCourses,
  getTeachingCourses,
} from "../../services/courseService";
import { useAuth } from "../../hooks/useAuth";
import { courseModulesPath } from "../learningContent/learningContent";
import { useAssessmentResource } from "./useAssessmentResource";
import "./assessments.css";
export default function AssessmentsPage() {
  const { user } = useAuth();
  const load = useCallback(
    () =>
      user?.role === "STUDENT"
        ? getCourses()
        : user?.role === "TEACHER"
          ? getTeachingCourses()
          : getCourseCatalog(),
    [user?.role],
  );
  const { data, error } = useAssessmentResource("assessment-courses", load);
  return (
    <section className="m4-page">
      <h1>Assessments</h1>
      <p>Open a course to see its assessments together with its lessons.</p>
      {error ? (
        <p role="alert">{error}</p>
      ) : !data ? (
        <p role="status">Loading courses…</p>
      ) : (
        <ul className="m4-list">
          {data.map((course) => (
            <li key={course.id} className="m4-card m4-row">
              <div>
                <h2>{course.title}</h2>
                <p>{course.instructor}</p>
              </div>
              <Link
                className="btn btn-dark"
                to={`${courseModulesPath(course.id)}${user?.role === "STUDENT" ? "" : "?view=teacher"}`}
              >
                Open modules
              </Link>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
