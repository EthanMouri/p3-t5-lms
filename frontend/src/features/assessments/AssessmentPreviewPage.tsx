/** Manager-only question preview which never consumes a student attempt. */
import { useCallback } from "react";
import { Link, useParams } from "react-router";
import { preview } from "./assessmentApi";
import { courseModulesPath } from "../learningContent/learningContent";
import { useAssessmentResource } from "./useAssessmentResource";
import AssessmentQuestions from "./AssessmentQuestions";

import "../../styles/Modules/CourseModules.css";
import "./assessments.css";
export default function AssessmentPreviewPage() {
  const id = Number(useParams().assessmentId);
  const load = useCallback(() => preview(id), [id]);
  const { data, error } = useAssessmentResource(`preview:${id}`, load);
  return (
    <main className="assessment-page">
      {error ? (
        <p role="alert">{error}</p>
      ) : !data ? (
        <p role="status">Loading preview…</p>
      ) : (
        <>
          <Link
            className="learning-back"
            to={courseModulesPath(data.assessment.courseId)}
          >
            ← Back to modules
          </Link>
          <p className="learning-eyebrow">
            Student preview · No attempt is used
          </p>
          <h1>{data.assessment.title}</h1>
          {data.randomized && (
            <p className="assessment-preview-warning">
              This is a sample preview. Students may receive different bank
              questions.
            </p>
          )}
          <p>{data.assessment.description}</p>
          <AssessmentQuestions questions={data.questions} />
        </>
      )}
    </main>
  );
}
