/** Loads permission-checked editor data before displaying the form. */
import { useCallback } from "react";
import { Link, useParams } from "react-router";
import { courseModulesPath } from "../learningContent/learningContent";
import { editor } from "./assessmentApi";
import { useAssessmentResource } from "./useAssessmentResource";
import AssessmentEditorForm from "./AssessmentEditorForm";

import "../../styles/Modules/CourseModules.css";
import "./assessments.css";
export default function AssessmentEditorPage() {
  const p = useParams();
  const course = Number(p.courseId);
  const module = p.moduleId ?? "";
  const id = p.assessmentId ? Number(p.assessmentId) : undefined;
  const load = useCallback(
    () => editor(course, module, id),
    [course, module, id],
  );
  const { data, error } = useAssessmentResource(
    `editor:${course}:${module}:${id}`,
    load,
  );
  return (
    <main className="assessment-page">
      <Link
        className="learning-back"
        to={`${courseModulesPath(course)}?view=edit`}
      >
        ← Back to modules
      </Link>
      {error ? (
        <p role="alert" className="learning-error">
          {error}
        </p>
      ) : data ? (
        <AssessmentEditorForm
          key={`${course}:${module}:${id}`}
          data={data}
          course={course}
          module={module}
          id={id}
        />
      ) : (
        <p role="status">Loading assessment editor…</p>
      )}
    </main>
  );
}
