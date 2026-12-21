/** @file Coordinates real course organization, publication labels, and student preview. */
import { useLayoutEffect, useRef, useState } from "react";
import type { DragEvent } from "react";
import {
  Link,
  Navigate,
  useLocation,
  useParams,
  useSearchParams,
} from "react-router";
import { LuBookOpen, LuLayers, LuPlus } from "react-icons/lu";
import type { CourseContentDrag } from "../../interfaces/Modules/CourseContentDrag";
import { useAuth } from "../../hooks/useAuth";
import { usePublishedCourseModules } from "../../hooks/usePublishedCourseModules";
import { useClassAccess } from "../../hooks/useClassAccess";
import { getLearningContentErrorMessage } from "../../utils/getLearningContentErrorMessage";
import { courseModulesPath } from "../../features/learningContent/learningContent";
import * as assessments from "../../features/assessments/assessmentApi";
import "../../features/assessments/assessments.css";
import * as management from "../../api/courseManagementApi";
import CourseModuleCard from "../../components/Modules/CourseModuleCard";
import PublishedCourseModuleCard from "../../components/Modules/PublishedCourseModuleCard";
import CreateModuleFooter from "../../components/Modules/CreateModuleFooter";
import ModuleNameForm from "../../components/Modules/ModuleNameForm";
import ConfirmationDialog from "../../components/shared/ConfirmationDialog";
import ClassReviewsSection from "../../components/Reviews/ClassReviewsSection";
import "../../styles/Modules/CourseModules.css";
import "../../styles/Lessons/LessonEditorForm.css";
import "../../styles/Modules/LessonPublicationStatus.css";

type Confirmation = {
  title: string;
  description: string;
  label: string;
  action: () => Promise<void>;
  message: string;
};

/** Teachers/admins start in edit mode; preview and student views use published content only. */
export default function CourseModulesPage() {
  const { courseId: rawId } = useParams();
  const courseId = Number(rawId);
  const { user, loading: authLoading } = useAuth();
  const [search, setSearch] = useSearchParams();
  const editing =
    search.get("view") === "edit" ||
    (!search.get("view") && !!user && user.role !== "STUDENT");
  const teacherView = search.get("view") === "teacher";
  const { data, error, errorStatus, loading, refresh, refreshing, offset, patchCompletion } =
    usePublishedCourseModules(courseId, editing);
  const classAccess = useClassAccess(courseId);
  const location = useLocation();
  const [pending, setPending] = useState(false);
  const [failure, setFailure] = useState("");
  const [notice, setNotice] = useState<string>(
    location.state?.savedMessage ?? "",
  );
  const [drag, setDrag] = useState<CourseContentDrag | null>(null);
  const [confirmation, setConfirmation] = useState<Confirmation | null>(null);
  const queuedDrop = useRef<(() => void) | null>(null);
  const busy = pending || loading || refreshing;
  const savedScroll = useRef<{ x: number; y: number } | null>(null);
  /** Reordering updates existing DOM nodes; restore the exact viewport before the refreshed data paints. */
  useLayoutEffect(() => {
    if (savedScroll.current && !refreshing && data) {
      const position = savedScroll.current;
      const restore = () =>
        window.scrollTo({
          left: position.x,
          top: position.y,
          behavior: "instant",
        });
      restore();
      savedScroll.current = null;
      const frame = requestAnimationFrame(restore);
      return () => cancelAnimationFrame(frame);
    }
  }, [data, refreshing]);
  /** A successful mutation triggers a fresh server read; errors remain visible. */
  async function change(action: () => Promise<void>, message: string) {
    savedScroll.current = { x: window.scrollX, y: window.scrollY };
    setPending(true);
    setFailure("");
    setNotice("");
    try {
      await action();
      refresh();
      setNotice(message);
    } catch (error) {
      savedScroll.current = null;
      if(error instanceof assessments.ReferencePendingError) {
        refresh();setNotice(error.message);return;
      }
      setFailure(getLearningContentErrorMessage(error, "save"));
      throw error;
    } finally {
      setPending(false);
    }
  }
  /** Handles ordinary buttons without an unhandled promise rejection. */
  function perform(action: () => Promise<void>, message: string) {
    void change(action, message).catch(() => {});
  }
  /** Keeps a failed deletion dialog open and leaves the stored content untouched on refusal. */
  async function confirmDelete() {
    if (!confirmation || busy) return;
    try {
      await change(confirmation.action, confirmation.message);
      setConfirmation(null);
    } catch {
      /* Displayed by change. */
    }
  }
  /** Moves complete modules using the existing server IDs. */
  function moveModule(sourceId: string, targetId: string) {
    if (!data || sourceId === targetId || busy) return;
    const ids = data.modules.map((module) => module.id);
    const from = ids.indexOf(sourceId);
    const to = ids.indexOf(targetId);
    if (from < 0 || to < 0) return;
    const [id] = ids.splice(from, 1);
    ids.splice(to, 0, id);
    perform(
      () => management.reorderModules(courseId, ids),
      "Module order saved.",
    );
  }
  /** Defers the write until native dragend so React does not remove the active handle early. */
  function startDrag(
    event: DragEvent<HTMLButtonElement>,
    source: CourseContentDrag,
  ) {
    if (busy || !data?.canManage || (source.kind === "item" && data.assessmentsAvailable === false)) {
      event.preventDefault();
      return;
    }
    queuedDrop.current = null;
    event.dataTransfer.effectAllowed = "move";
    event.dataTransfer.setData("text/plain", JSON.stringify(source));
    setDrag(source);
  }
  /** Applies one queued operation after the browser completes its drag gesture. */
  function finishDrag() {
    const action = queuedDrop.current;
    queuedDrop.current = null;
    setDrag(null);
    action?.();
  }
  /** Reorders mixed rows, or moves a lesson between modules without copying it. */
  function dropItem(targetId: string, index: number) {
    if (!data || drag?.kind !== "item" || busy) return;
    const source = data.modules.find((module) => module.id === drag.moduleId);
    if (!source) return;
    if (drag.lessonId) {
      const lessonId = drag.lessonId;
      perform(
        () =>
          management.moveLesson(courseId, lessonId, source.id, targetId, index),
        "Lesson order saved.",
      );
    } else if (drag.assessmentId) {
      const id = drag.assessmentId;
      perform(
        () => assessments.moveAssessment(courseId,id, source.id, targetId, index),
        "Assessment order saved.",
      );
    } else if (source.id === targetId) {
      const ids = source.items.map((item) => item.id);
      const from = ids.indexOf(drag.itemId);
      if (from < 0) return;
      const [id] = ids.splice(from, 1);
      ids.splice(from < index ? index - 1 : index, 0, id);
      perform(
        () => management.reorderItems(courseId, source.id, ids),
        "Content order saved.",
      );
    }
  }
  /** A progress icon updates without rebuilding module cards; a failed save restores its prior state. */
  async function complete(id: string, done: boolean) {
    setPending(true);
    setFailure("");
    patchCompletion(id, done);
    try {
      await assessments.completeLesson(courseId, id, done);
      setNotice(done ? "Lesson marked complete." : "Completion removed.");
    } catch (error) {
      patchCompletion(id, !done);
      if(error instanceof assessments.ReferencePendingError) {
        refresh();setNotice(error.message);return;
      }
      setFailure(getLearningContentErrorMessage(error, "save"));
    } finally {
      setPending(false);
    }
  }
  if (authLoading) return <p role="status">Checking your account…</p>;
  if (!user) return <Navigate to="/login" replace />;
  if (editing && user.role === "STUDENT")
    return <Navigate to={courseModulesPath(courseId)} replace />;
  const modules =
    data?.modules.filter((module) => editing || module.items.length > 0) ?? [];
  const lessonCount = modules.reduce(
    (sum, module) =>
      sum + module.items.filter((item) => item.kind === "lesson").length,
    0,
  );
  return (
    <main className="learning-page learning-course-page">
      <div className="learning-container">
        <nav aria-label="Course navigation">
          <Link className="learning-back" to="/dashboard">
            ← Back to courses
          </Link>
        </nav>
        <header className="learning-page__header learning-course-hero">
          <div>
            <p className="learning-eyebrow">
              Course {courseId} · Learning content
            </p>
            <h1>{data?.courseTitle ?? classAccess.title ?? "Course modules"}</h1>
            <p>
              {editing
                ? "Organize the next steps in your course."
                : "Build your understanding, one lesson at a time."}
            </p>
          </div>
          <span className="learning-hero-symbol" aria-hidden="true">
            <LuLayers />
          </span>
        </header>
        {data?.canManage && (
          <div
            className="lesson-form__view-controls"
            role="group"
            aria-label="Course view"
          >
            <button
              type="button"
              className="learning-button learning-button--secondary"
              aria-pressed={editing}
              disabled={busy}
              onClick={() => setSearch({ view: "edit" })}
            >
              Edit mode
            </button>
            <button
              type="button"
              className="learning-button learning-button--secondary"
              aria-pressed={!editing && !teacherView}
              disabled={busy}
              onClick={() => setSearch({ view: "preview" })}
            >
              Student preview
            </button>
            <button
              type="button"
              className="learning-button learning-button--secondary"
              aria-pressed={teacherView}
              disabled={busy}
              onClick={() => setSearch({ view: "teacher" })}
            >
              Teacher View
            </button>
          </div>
        )}
        {loading && <p role="status">Loading modules…</p>}
        {error &&
          (user.role === "STUDENT" && !classAccess.isEnrolled && !classAccess.error && errorStatus === 403 ? (
            <div className="learning-course-preview">
              {classAccess.description && <p>{classAccess.description}</p>}
              <p
                className="learning-course-preview__hint"
                style={{ color: "#64748b" }}
              >
                Enroll in this course to access its lessons.
              </p>
            </div>
          ) : (
            <p className="learning-error" role="alert">
              {classAccess.error ?? error}
            </p>
          ))}
        {failure && !confirmation && (
          <p className="learning-error" role="alert">
            {failure}
          </p>
        )}
        <p className="learning-notice" role="status">
          {notice}
        </p>
        {data?.assessmentsAvailable === false && (
          <p role="status" className="learning-error">Assessment information is temporarily unavailable. Lessons remain available; mixed item reordering is disabled.</p>
        )}
        {data && !loading && (
          <>
            <div className="learning-course-overview">
              <div>
                <LuLayers aria-hidden="true" />
                <strong>{modules.length}</strong>
                <span>Modules</span>
              </div>
              <div>
                <LuBookOpen aria-hidden="true" />
                <strong>{lessonCount}</strong>
                <span>{editing ? "Lessons" : "Published lessons"}</span>
              </div>
            </div>
            {editing && data.canManage && (
              <section className="learning-create" aria-label="Create module">
                <div className="learning-create__heading">
                  <span>
                    <LuPlus aria-hidden="true" />
                  </span>
                  <div>
                    <h2>Add a module</h2>
                    <p>Give the next part of your course a home.</p>
                  </div>
                </div>
                <ModuleNameForm
                  label="New module name"
                  submitLabel="Create module"
                  onSubmit={(name) =>
                    change(
                      () => management.createModule(courseId, name),
                      "Module created.",
                    )
                  }
                />
              </section>
            )}
            <div className="learning-module-list" aria-busy={pending}>
              {modules.map((module, index) =>
                editing && data.canManage ? (
                  <CourseModuleCard
                    key={module.id}
                    module={module}
                    modules={data.modules}
                    number={index + 1}
                    courseId={courseId}
                    pending={busy}
                    first={index === 0}
                    last={index === modules.length - 1}
                    drag={drag}
                    onStartDrag={startDrag}
                    onEndDrag={finishDrag}
                    onDropModule={() => {
                      if (drag?.kind === "module") {
                        const sourceId = drag.moduleId;
                        queuedDrop.current = () =>
                          moveModule(sourceId, module.id);
                      }
                    }}
                    onDropItem={(position) => {
                      queuedDrop.current = () => dropItem(module.id, position);
                    }}
                    onMoveModule={(direction) =>
                      moveModule(module.id, modules[index + direction].id)
                    }
                    onRename={(name) =>
                      change(
                        () =>
                          management.renameModule(courseId, module.id, name),
                        "Module renamed.",
                      )
                    }
                    onDeleteModule={() => {
                      setFailure("");
                      setConfirmation({
                        title: "Delete this module?",
                        description: `“${module.name}” is empty and will be removed.`,
                        label: "Delete module",
                        action: () =>
                          management.deleteModule(courseId, module.id),
                        message: "Module deleted.",
                      });
                    }}
                    onDeleteAssessment={(id, title) => {
                      setFailure("");
                      setConfirmation({
                        title: "Delete this assessment?",
                        description: `“${title}” will be removed from this course. Submitted results are kept.`,
                        label: "Delete assessment",
                        action: () => assessments.deleteAssessment(courseId,id),
                        message: "Assessment deleted.",
                      });
                    }}
                    onTransferAssessment={(id, target) =>
                      perform(
                        () => assessments.moveAssessment(courseId,id, module.id, target),
                        "Assessment moved.",
                      )
                    }
                    onDeleteLesson={(id, title) => {
                      setFailure("");
                      setConfirmation({
                        title: "Delete this lesson?",
                        description: `“${title}” will be removed from this course and will no longer be available to students.`,
                        label: "Delete lesson",
                        action: () => management.deleteLesson(courseId, id),
                        message: "Lesson deleted.",
                      });
                    }}
                    onReorder={(ids) =>
                      perform(
                        () => management.reorderItems(courseId, module.id, ids),
                        "Lesson order saved.",
                      )
                    }
                    onTransfer={(id, target) =>
                      perform(
                        () =>
                          management.moveLesson(
                            courseId,
                            id,
                            module.id,
                            target,
                          ),
                        "Lesson moved to its new module.",
                      )
                    }
                  />
                ) : (
                  <PublishedCourseModuleCard
                    key={module.id}
                    module={module}
                    number={index + 1}
                    courseId={courseId}
                    assessments={data.assessments}
                    completed={data.completedLessonIds}
                    mode={
                      data.canManage
                        ? teacherView
                          ? "teacher"
                          : "preview"
                        : "student"
                    }
                    offset={offset}
                    pending={pending}
                    onComplete={(id, done) => void complete(id, done)}
                  />
                ),
              )}
            </div>
            {editing && data.canManage && (
              <CreateModuleFooter
                pending={busy}
                onCreate={(name) =>
                  change(
                    () => management.createModule(courseId, name),
                    "Module created.",
                  )
                }
              />
            )}
            {!modules.length && (
              <p className="learning-empty">
                {editing
                  ? "No modules have been added yet."
                  : "No published content is available yet."}
              </p>
            )}
          </>
        )}
        {Number.isFinite(courseId) && (
          <ClassReviewsSection
            classId={courseId}
            className={data?.courseTitle ?? classAccess.title ?? ""}
            userId={user.userId}
            canReview={user.role === "STUDENT" && classAccess.isEnrolled}
          />
        )}
      </div>
      {confirmation && (
        <ConfirmationDialog
          title={confirmation.title}
          description={confirmation.description}
          confirmLabel={confirmation.label}
          pending={pending}
          error={failure}
          onCancel={() => {
            setConfirmation(null);
            setFailure("");
          }}
          onConfirm={() => void confirmDelete()}
        />
      )}
    </main>
  );
}
