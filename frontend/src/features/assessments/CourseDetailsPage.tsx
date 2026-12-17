/** Displays catalog details before enrollment. */
import { useCallback } from "react";
import { Link, useParams } from "react-router";
import { getCourseCatalog } from "../../services/courseService";
import { useAssessmentResource } from "./useAssessmentResource";
import "./assessments.css";
export default function CourseDetailsPage() {
  const id = Number(useParams().courseId);
  const load = useCallback(() => getCourseCatalog(), []);
  const { data, error } = useAssessmentResource("course-detail", load);
  const course = data?.find((c) => c.id === id);
  return (
    <section className="m4-page">
      <Link to="/dashboard/enrollment">← Back to enrollment</Link>
      {error ? (
        <p role="alert">{error}</p>
      ) : !data ? (
        <p role="status">Loading course…</p>
      ) : !course ? (
        <h1>Course not found</h1>
      ) : (
        <article className="m4-card">
          <h1>{course.title}</h1>
          <p>{course.description}</p>
          <p>
            {course.instructor} · {course.lessons} lessons ·{" "}
            {course.durationHours} hours
          </p>
        </article>
      )}
    </section>
  );
}
