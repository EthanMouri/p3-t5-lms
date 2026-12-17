/** @file Loads an authorized database draft and connects the existing rich lesson form. */
import { useMemo } from "react";
import { Link, Navigate, useLocation, useParams } from "react-router";
import type { Lesson } from "../../interfaces/Lessons/Lesson";
import type { LearningActor } from "../../features/learningContent/learningContent";
import { courseModulesPath, lessonEditorPath } from "../../features/learningContent/learningContent";
import { useAuth } from "../../hooks/useAuth";
import { useLessonEditor } from "../../hooks/useLessonEditor";
import { toFrontendRole } from "../../utils/toFrontendRole";
import { createDatabaseLesson, saveDatabaseLesson } from "../../api/lessonEditorApi";
import { getLearningContentErrorMessage } from "../../utils/getLearningContentErrorMessage";
import LessonEditorForm from "../../components/Lessons/Editor/LessonEditorForm";

/** Shows a form only after the backend confirms teacher ownership or admin access. */
export default function LessonEditorPage() {
  const { courseId: rawId, moduleId, lessonId } = useParams();
  const courseId = Number(rawId);
  const { user, loading: authLoading } = useAuth();
  const { data: editor, module, error: editorError, loading: editorLoading } = useLessonEditor(courseId, lessonId, moduleId);
  const location = useLocation();
  const blankLesson = useMemo<Lesson>(() => ({ id: crypto.randomUUID(), moduleId: moduleId ?? "", name: "",
    learningObjectives: [""], description: { type: "doc", content: [{ type: "paragraph" }] } }), [moduleId]);
  if (authLoading) return <p role="status">Checking your account…</p>;
  if (!user) return <Navigate to="/login" replace />;
  const actualRole = toFrontendRole(user.role);
  const backTo = `${courseModulesPath(courseId)}?view=edit`;
  const failure = editorError ?? (!moduleId || !Number.isInteger(courseId) || courseId < 1 ? "Choose a valid course and module." : undefined);
  if (failure) return <main className="learning-page"><div className="learning-container">
    <p className="learning-error" role="alert">{failure}</p><Link className="learning-back" to={backTo}>Back to course modules</Link>
  </div></main>;
  if (editorLoading || !module || lessonId && !editor) return <p role="status">Loading lesson editor…</p>;
  if (editor && editor.moduleId !== moduleId)
    return <Navigate to={lessonEditorPath(courseId, editor.moduleId, editor.id)} replace />;
  const actor: LearningActor = { id: user.userId, role: actualRole, teachingCourseIds: [courseId] };
  const initialLesson: Lesson = editor ? { ...editor.draft, id: editor.id, moduleId: editor.moduleId } : blankLesson;
  return <LessonEditorForm key={`${location.pathname}:${user.userId}:${editor?.version ?? "new"}`}
    initialLesson={initialLesson} courseId={courseId} actor={actor} isNew={!lessonId} moduleName={module.moduleName}
    onSave={async (lesson, publish) => {
      try {
        if (lessonId && editor) await saveDatabaseLesson(courseId, lesson, editor.version, publish);
        else await createDatabaseLesson(courseId, module.moduleId, lesson, publish);
      } catch (error) { throw new Error(getLearningContentErrorMessage(error, "save"), { cause: error }); }
    }} />;
}
