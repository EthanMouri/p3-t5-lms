/** @file Displays one published lesson loaded from the real Spring endpoint. */
import { Link, Navigate, useParams } from "react-router";
import { useAuth } from "../../hooks/useAuth";
import { usePublishedLesson } from "../../hooks/usePublishedLesson";
import { courseModulesPath, lessonEditorPath } from "../../features/learningContent/learningContent";
import LessonPage from "./LessonPage";
import LessonCompletionControl from "../../components/Lessons/LessonCompletionControl";
import "../../features/assessments/assessments.css";
import { LuPencil } from "react-icons/lu";
import "../../styles/Modules/CourseModules.css";

/** All readers see published content; opening a route uses the current login identity. */
export default function SavedLessonPage() {
  const { courseId: rawId, lessonId } = useParams();
  const courseId = Number(rawId);
  const { user, loading: authLoading } = useAuth();
  const { lesson, error, loading, completed, canManage } = usePublishedLesson(courseId, lessonId);
  if (authLoading) return <p role="status">Checking your account…</p>;
  if (!user) return <Navigate to="/login" replace />;
  const backTo = courseModulesPath(courseId);
  if (error)
    return (
      <main className="learning-page"><div className="learning-container">
        <p className="learning-error" role="alert">{error}</p>
        <Link className="learning-back" to={backTo}>← Back to course modules</Link>
      </div></main>
    );
  if (loading || !lesson) return <p role="status">Loading lesson…</p>;
  return <>
    <aside className="learning-manager-bar">
      <LessonCompletionControl key={`${user.userId}:${lesson.id}`} course={courseId} lesson={lesson.id!} initial={completed} taught={user.role !== "STUDENT"}/>
      {canManage && <>
      <span>Published lesson preview</span>
      <Link className="learning-button learning-button--secondary" to={lessonEditorPath(courseId, lesson.moduleId, lesson.id)}>
        <LuPencil aria-hidden="true" />Edit lesson
      </Link>
    </>}
    </aside>
    <LessonPage lesson={lesson} backTo={backTo} backLabel="Back to course modules" />
  </>;
}
