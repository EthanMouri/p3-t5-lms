/** @file Edits a complete lesson, with separate draft saving and student preview. */
import { useEffect, useState } from "react";
import { useNavigate } from "react-router";
import { LuCircleHelp, LuVideo } from "react-icons/lu";
import type { Lesson } from "../../../interfaces/Lessons/Lesson";
import type { LessonContent } from "../../../interfaces/Lessons/LessonContent";
import type { LearningActor } from "../../../features/learningContent/learningContent";
import { courseModulesPath } from "../../../features/learningContent/learningContent";
import { saveLesson } from "../../../features/learningContent/learningContentService";
import { validateLesson } from "../../../features/learningContent/validateLesson";
import { hasLessonContent } from "../../../utils/Lessons/hasLessonContent";
import LessonView from "../LessonView";
import CollapsibleLessonSection from "../CollapsibleLessonSection";
import LessonEditorSection from "./LessonEditorSection";
import LessonPracticeQuestionsEditor from "./LessonPracticeQuestionsEditor";
import "../../../styles/Modules/CourseModules.css";
import "../../../styles/Lessons/LessonEditorForm.css";

const richSections = [
  { key: "description", title: "Topic explanation" },
  { key: "realWorldExample", title: "Real world example" },
  { key: "implementation", title: "Implementation" },
  { key: "practiceActivity", title: "Practice activity" },
  { key: "practiceSolution", title: "Practice solution" },
] as const;
type OptionalSection =
  | "videoUrl"
  | "realWorldExample"
  | "implementation"
  | "practiceActivity"
  | "practiceSolution"
  | "practiceQuestions";
type Props = {
  initialLesson: Lesson;
  courseId: number;
  actor: LearningActor;
  isNew: boolean;
  moduleName: string;
  initialNotice?: string;
  onSave?: (lesson: Lesson, publish: boolean) => Promise<void>;
};
/** Creates a valid empty Tiptap document without sharing mutable content between fields. */
function emptyContent(): LessonContent {
  return { type: "doc", content: [{ type: "paragraph" }] };
}
/** Initializes the optional-section checkboxes from saved lesson data. */
function includedSections(lesson: Lesson): Record<OptionalSection, boolean> {
  return {
    videoUrl: !!lesson.videoUrl,
    realWorldExample: hasLessonContent(lesson.realWorldExample),
    implementation: hasLessonContent(lesson.implementation),
    practiceActivity: hasLessonContent(lesson.practiceActivity),
    practiceSolution: hasLessonContent(lesson.practiceSolution),
    practiceQuestions: !!lesson.practiceQuestions?.length,
  };
}
/** Owns the unsaved lesson; individual editors only report their changed JSON. */
export default function LessonEditorForm({
  initialLesson,
  courseId,
  actor,
  isNew,
  moduleName,
  initialNotice = "",
  onSave,
}: Props) {
  const navigate = useNavigate();
  const [draft, setDraft] = useState<Lesson>(() =>
    structuredClone(initialLesson),
  );
  const [enabled, setEnabled] = useState(() => includedSections(initialLesson));
  const [preview, setPreview] = useState(false);
  const [errors, setErrors] = useState<string[]>([]);
  const [pending, setPending] = useState(false);
  const [notice, setNotice] = useState(initialNotice);
  const [savedSignature, setSavedSignature] = useState(() =>
    JSON.stringify({
      draft: initialLesson,
      enabled: includedSections(initialLesson),
    }),
  );
  const dirty = JSON.stringify({ draft, enabled }) !== savedSignature;
  useEffect(() => {
    /** Warns before closing/reloading a tab that contains unsaved typing. */
    function warn(event: BeforeUnloadEvent) {
      if (dirty) {
        event.preventDefault();
        event.returnValue = "";
      }
    }
    window.addEventListener("beforeunload", warn);
    return () => window.removeEventListener("beforeunload", warn);
  }, [dirty]);
  /** Keeps React state immutable so the preview receives the latest section. */
  function update<K extends keyof Lesson>(key: K, value: Lesson[K]) {
    setDraft((previous) => ({ ...previous, [key]: value }));
    setNotice("");
  }
  /** Only included, nonempty optional sections are sent to persistence or student preview. */
  function preparedLesson(): Lesson {
    const lesson = structuredClone(draft);
    for (const key of [
      "realWorldExample",
      "implementation",
      "practiceActivity",
      "practiceSolution",
    ] as const) {
      if (!enabled[key] || !hasLessonContent(lesson[key])) delete lesson[key];
    }
    if (!enabled.videoUrl || !lesson.videoUrl?.trim()) delete lesson.videoUrl;
    else lesson.videoUrl = lesson.videoUrl.trim();
    if (!enabled.practiceQuestions || !lesson.practiceQuestions?.length)
      delete lesson.practiceQuestions;
    return lesson;
  }
  /** Saves the validated lesson, then returns to modules only after the write succeeds. */
  async function save(publish: boolean) {
    const lesson = preparedLesson();
    const problems = validateLesson(lesson);
    setErrors(problems);
    setNotice("");
    if (problems.length) return;
    setPending(true);
    try {
      if (onSave) await onSave(lesson, publish);
      else await saveLesson(actor, courseId, lesson.moduleId, lesson, publish);
      setSavedSignature(JSON.stringify({ draft, enabled }));
      navigate(courseModulesPath(courseId) + (onSave ? "?view=edit" : ""), {
        replace: isNew,
        state: { savedMessage: publish ? "Lesson published." : "Draft saved." },
      });
    } catch (error) {
      setErrors([
        error instanceof Error ? error.message : "Could not save the lesson.",
      ]);
    } finally {
      setPending(false);
    }
  }
  /** Returns to the containing course without silently discarding a draft. */
  function leave() {
    if (!dirty || window.confirm("Leave without saving your lesson changes?"))
      navigate(courseModulesPath(courseId) + (onSave ? "?view=edit" : ""));
  }
  return (
    <main
      className={`learning-page lesson-author-page ${preview ? "lesson-author-page--preview" : ""}`}
    >
      <div className="learning-container">
        <button type="button" className="learning-back" onClick={leave}>
          ← Back to course modules
        </button>
        <header className="learning-page__header">
          <p className="learning-eyebrow">{moduleName}</p>
          <h1>{isNew ? "Create lesson" : "Edit lesson"}</h1>
          <p>
            Save a draft while you work. Publish when it is ready for students.
          </p>
        </header>
        <div
          className="lesson-form__view-controls"
          role="group"
          aria-label="Lesson editor view"
        >
          <button
            type="button"
            aria-pressed={!preview}
            onClick={() => setPreview(false)}
          >
            Edit lesson
          </button>
          <button
            type="button"
            aria-pressed={preview}
            onClick={() => setPreview(true)}
          >
            Student preview
          </button>
        </div>
        {!!errors.length && (
          <div className="learning-error" role="alert">
            <p>Fix these items before saving:</p>
            <ul>
              {errors.map((error) => (
                <li key={error}>{error}</li>
              ))}
            </ul>
          </div>
        )}
        <p className="learning-notice" role="status">
          {notice}
        </p>
        <div hidden={preview} className="lesson-form">
          <section
            className="lesson-form__basics"
            aria-label="Required lesson information"
          >
            <p className="lesson-form__kicker">REQUIRED INFORMATION</p>
            <h2>Lesson details</h2>
            <p className="lesson-form__intro">
              A clear name and learning goals help students know where they are
              headed.
            </p>
            <label className="lesson-form__field">
              Lesson name
              <input
                value={draft.name}
                onChange={(event) => update("name", event.target.value)}
              />
            </label>
            <fieldset className="lesson-form__objectives">
              <legend>Learning objectives</legend>
              {draft.learningObjectives.map((objective, index) => (
                <div className="lesson-form__objective" key={index}>
                  <input
                    aria-label={`Learning objective ${index + 1}`}
                    value={objective}
                    onChange={(event) =>
                      update(
                        "learningObjectives",
                        draft.learningObjectives.map((text, position) =>
                          position === index ? event.target.value : text,
                        ),
                      )
                    }
                  />
                  <button
                    type="button"
                    className="learning-button learning-button--danger learning-button--small"
                    disabled={draft.learningObjectives.length <= 1}
                    onClick={() =>
                      update(
                        "learningObjectives",
                        draft.learningObjectives.filter(
                          (_, position) => position !== index,
                        ),
                      )
                    }
                  >
                    Remove objective {index + 1}
                  </button>
                </div>
              ))}
              <button
                type="button"
                className="learning-button learning-button--create"
                onClick={() =>
                  update("learningObjectives", [
                    ...draft.learningObjectives,
                    "",
                  ])
                }
              >
                Add objective
              </button>
            </fieldset>
          </section>
          {richSections.map(({ key, title }) => (
            <LessonEditorSection
              key={key}
              title={title}
              required={key === "description"}
              enabled={key === "description" || enabled[key]}
              content={draft[key] ?? emptyContent()}
              onToggle={() => {
                if (key !== "description")
                  setEnabled((previous) => ({
                    ...previous,
                    [key]: !previous[key],
                  }));
              }}
              onChange={(content) => update(key, content)}
            />
          ))}
          <section className="lesson-form__section">
            <label className="lesson-form__toggle">
              <input
                type="checkbox"
                checked={enabled.videoUrl}
                onChange={() =>
                  setEnabled((previous) => ({
                    ...previous,
                    videoUrl: !previous.videoUrl,
                  }))
                }
              />
              Include video lecture
            </label>
            <div hidden={!enabled.videoUrl}>
              <CollapsibleLessonSection
                title="Video lecture"
                icon={<LuVideo />}
              >
                <label className="lesson-form__field">
                  YouTube video URL
                  <input
                    type="url"
                    value={draft.videoUrl ?? ""}
                    onChange={(event) => update("videoUrl", event.target.value)}
                    placeholder="https://www.youtube.com/watch?v=…"
                  />
                </label>
              </CollapsibleLessonSection>
            </div>
          </section>
          <section className="lesson-form__section">
            <label className="lesson-form__toggle">
              <input
                type="checkbox"
                checked={enabled.practiceQuestions}
                onChange={() =>
                  setEnabled((previous) => ({
                    ...previous,
                    practiceQuestions: !previous.practiceQuestions,
                  }))
                }
              />
              Include practice questions
            </label>
            <div hidden={!enabled.practiceQuestions}>
              <CollapsibleLessonSection
                title="Practice questions"
                icon={<LuCircleHelp />}
              >
                <LessonPracticeQuestionsEditor
                  questions={draft.practiceQuestions ?? []}
                  onChange={(questions) =>
                    update("practiceQuestions", questions)
                  }
                />
              </CollapsibleLessonSection>
            </div>
          </section>
        </div>
      </div>
      {preview && (
        <div className="lesson-form__preview lesson-page">
          <LessonView lesson={preparedLesson()} />
        </div>
      )}
      <div className="learning-container">
        <footer className="lesson-form__save">
          <span>
            {dirty
              ? "Unsaved changes"
              : isNew
                ? "New lesson · not saved"
                : "All changes saved"}
          </span>
          <div className="lesson-form__actions">
            <button
              className="learning-button learning-button--danger"
              type="button"
              onClick={leave}
              disabled={pending}
            >
              Cancel
            </button>
            <button
              className="learning-button learning-button--secondary"
              type="button"
              disabled={pending}
              onClick={() => void save(false)}
            >
              Save draft
            </button>
            <button
              className="learning-button learning-button--create"
              type="button"
              disabled={pending}
              onClick={() => void save(true)}
            >
              {pending ? "Saving…" : "Publish lesson"}
            </button>
          </div>
        </footer>
      </div>
    </main>
  );
}
