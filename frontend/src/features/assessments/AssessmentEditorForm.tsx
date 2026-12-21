/** Owns one assessment draft, fixed questions, optional random bank, and a safe student preview. */
import { useState } from "react";
import { Link, useNavigate } from "react-router";
import { LuTriangleAlert } from "react-icons/lu";
import { courseModulesPath } from "../learningContent/learningContent";
import { saveAssessment, draftQuestions, ReferencePendingError } from "./assessmentApi";
import type { AssessmentSave, BankQuestion, EditorData } from "./assessment";
import AssessmentQuestions from "./AssessmentQuestions";
import AssessmentQuestionListEditor from "./AssessmentQuestionListEditor";
import { getLearningContentErrorMessage } from "../../utils/getLearningContentErrorMessage";
/** Browser date/time inputs show local time; the API receives an absolute UTC instant. */
function localDate(value: string) {
  const d = new Date(value);
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000)
    .toISOString()
    .slice(0, 16);
}
export default function AssessmentEditorForm({
  data,
  course,
  module,
  id,
}: {
  data: EditorData;
  course: number;
  module: string;
  id?: number;
}) {
  const navigate = useNavigate();
  const a = data.assessment;
  const [title, setTitle] = useState(a.title);
  const [description, setDescription] = useState(a.description ?? "");
  const [opens, setOpens] = useState(localDate(a.startAt));
  const [due, setDue] = useState(localDate(a.dueAt));
  const [limit, setLimit] = useState(a.timeLimitMinutes?.toString() ?? "");
  const [allowed, setAllowed] = useState(a.maxAttempts);
  const [fixed, setFixed] = useState(data.fixedQuestions);
  const [enabled, setEnabled] = useState(data.bankEnabled);
  const [draw, setDraw] = useState(data.bankDrawCount);
  const [bank, setBank] = useState(data.bankQuestions);
  const [preview, setPreview] = useState(false);
  const [pending, setPending] = useState(false);
  const [action, setAction] = useState<"draft" | "publish">("draft");
  const [error, setError] = useState("");
  const [lessonId, setLessonId] = useState("");
  const [aiCount, setAiCount] = useState(3);
  const [version,setVersion]=useState(a.version);
  async function generate() {
    if (!id || !lessonId.trim()) return;
    setPending(true); setError("");
    try {
      const saved=await saveAssessment(course,module,id,buildInput(false));
      setVersion(saved.version);
      const generated=await draftQuestions(id,lessonId.trim(),aiCount);
      setVersion(generated.assessment.version);
      setFixed(generated.fixedQuestions);
    } catch(e) { setError(getLearningContentErrorMessage(e)); }
    finally { setPending(false); }
  }
  const back = `${courseModulesPath(course)}?view=edit`;
  /** The preview contains no correct-answer IDs and never creates a graded attempt. */
  const sample = [
    ...fixed,
    ...(enabled ? bank.slice(0, Math.max(0, draw)) : []),
  ].map(({ id, prompt, options }) => ({ id, prompt, options }));
  function changeBank(value: BankQuestion[]) {
    setBank(value);
    if (draw > value.length) setDraw(value.length);
    else if (enabled && draw === 0 && value.length > 0) setDraw(1);
  }
  function buildInput(publish:boolean): AssessmentSave {
      return {
        title,
        description,
        startAt: new Date(opens).toISOString(),
        dueAt: new Date(due).toISOString(),
        timeLimitMinutes: limit.trim() ? Number(limit) : null,
        maxAttempts: allowed,
        fixedQuestions: fixed,
        bankEnabled: enabled,
        bankDrawCount: draw,
        bankQuestions: bank,
        publish,
        version,
      };
  }
  async function save(publish: boolean) {
    setPending(true);
    setAction(publish ? "publish" : "draft");
    setError("");
    try {
      await saveAssessment(course,module,id,buildInput(publish));
      navigate(back, {
        state: {
          savedMessage: publish
            ? "Assessment published."
            : "Assessment draft saved.",
        },
      });
    } catch (e) {
      if(e instanceof ReferencePendingError) navigate(back,{state:{savedMessage:e.message}});
      else setError(getLearningContentErrorMessage(e));
    } finally {
      setPending(false);
    }
  }
  return (
    <>
      <p className="learning-eyebrow">{data.moduleName}</p>
      <header className="assessment-editor-heading">
        <h1>{id ? "Edit assessment" : "Create assessment"}</h1>
        <span
          className={`learning-content-row__status learning-content-row__status--${data.publicationStatus.toLowerCase().replaceAll(" ", "-")}`}
        >
          {data.publicationStatus}
        </span>
      </header>
      <div
        className="lesson-form__view-controls"
        role="group"
        aria-label="Assessment editor view"
      >
        <button
          type="button"
          className="learning-button learning-button--secondary"
          aria-pressed={!preview}
          onClick={() => setPreview(false)}
        >
          Edit view
        </button>
        <button
          type="button"
          className="learning-button learning-button--secondary"
          aria-pressed={preview}
          onClick={() => setPreview(true)}
        >
          Student preview
        </button>
      </div>
      {enabled && (
        <p className="assessment-preview-warning" role="note">
          <LuTriangleAlert aria-hidden="true" />
          The question bank is enabled. Student preview shows one sample; each
          attempt may receive different bank questions.
        </p>
      )}
      <form
        onSubmit={(e) => {
          e.preventDefault();
          const submitter = (e.nativeEvent as SubmitEvent)
            .submitter as HTMLButtonElement | null;
          void save(submitter?.value === "publish");
        }}
      >
        <fieldset disabled={pending}>
          {preview ? (
            <section className="assessment-student-preview">
              <h2>{title || "Untitled assessment"}</h2>
              <p>{description}</p>
              {sample.length ? (
                <AssessmentQuestions questions={sample} />
              ) : (
                <p>No questions to preview yet.</p>
              )}
            </section>
          ) : (
            <>
              <section className="m4-card assessment-fields">
                <label className="full">
                  Assessment name
                  <input
                    required
                    maxLength={255}
                    value={title}
                    onChange={(e) => setTitle(e.target.value)}
                  />
                </label>
                <label className="full">
                  Description
                  <textarea
                    maxLength={1000}
                    value={description}
                    onChange={(e) => setDescription(e.target.value)}
                  />
                </label>
                <label>
                  Opens on
                  <input
                    type="datetime-local"
                    required
                    value={opens}
                    onChange={(e) => setOpens(e.target.value)}
                  />
                </label>
                <label>
                  Due by
                  <input
                    type="datetime-local"
                    required
                    value={due}
                    min={opens}
                    onChange={(e) => setDue(e.target.value)}
                  />
                </label>
                <label>
                  Time limit (minutes)
                  <input
                    type="number"
                    min={1}
                    step={1}
                    value={limit}
                    placeholder="None"
                    onChange={(e) => setLimit(e.target.value)}
                  />
                </label>
                <label>
                  Attempts per student
                  <input
                    type="number"
                    required
                    min={1}
                    step={1}
                    value={allowed}
                    onChange={(e) => setAllowed(Number(e.target.value))}
                  />
                </label>
              </section>
              <section className="assessment-editor-group">
                <h2>Regular questions ({fixed.length})</h2>
                {id ? <div className="m4-card">
                  <h3>Sample question drafts</h3>
                  <p>Save other edits first. Generated questions are saved as drafts; review them before publishing.</p>
                  <label>Published lesson ID<input value={lessonId} onChange={e => setLessonId(e.target.value)} /></label>
                  <label>Number of questions<input type="number" min={1} max={10} value={aiCount} onChange={e => setAiCount(Number(e.target.value))} /></label>
                  <button type="button" className="btn btn-outline" disabled={!lessonId.trim() || aiCount < 1 || aiCount > 10 || pending} onClick={() => void generate()}>Generate sample questions</button>
                  <small>Development examples only; no AI model is used. Review and edit before publishing.</small>
                </div> : <p>Save a draft to enable Sample question drafting.</p>}
                <p>Every student receives these questions in this order.</p>
                <AssessmentQuestionListEditor
                  questions={fixed}
                  onChange={setFixed}
                />
              </section>
              <section className="assessment-editor-group assessment-bank-group">
                <label className="assessment-bank-switch">
                  <input
                    type="checkbox"
                    checked={enabled}
                    onChange={(e) => {
                      setEnabled(e.target.checked);
                      if (e.target.checked && draw === 0 && bank.length)
                        setDraw(1);
                    }}
                  />
                  Enable question bank
                </label>
                <p>
                  Bank questions belong only to this assessment. Randomly chosen
                  questions appear after the regular questions.
                </p>
                {enabled && (
                  <>
                    <label className="assessment-bank-draw">
                      Random questions per attempt
                      <input
                        type="number"
                        min={bank.length ? 1 : 0}
                        max={bank.length}
                        step={1}
                        value={draw}
                        onChange={(e) => setDraw(Number(e.target.value))}
                      />
                      <span>
                        {bank.length}{" "}
                        {bank.length === 1 ? "question" : "questions"} available
                        in this bank
                      </span>
                    </label>
                    <AssessmentQuestionListEditor
                      questions={bank}
                      bank
                      onChange={changeBank}
                    />
                  </>
                )}
              </section>
            </>
          )}
          {error && (
            <p role="alert" className="learning-error">
              {error}
            </p>
          )}
          <footer className="assessment-editor-actions">
            <Link
              className="learning-button learning-button--danger"
              aria-disabled={pending}
              onClick={(e) => {
                if (pending) e.preventDefault();
              }}
              to={back}
            >
              Cancel
            </Link>
            <button
              type="submit"
              value="draft"
              className="learning-button learning-button--secondary"
              disabled={pending}
            >
              {pending && action === "draft" ? "Saving…" : "Save draft"}
            </button>
            <button
              type="submit"
              value="publish"
              className="learning-button learning-button--create"
              disabled={pending || sample.length === 0}
            >
              {pending && action === "publish"
                ? "Publishing…"
                : "Publish assessment"}
            </button>
          </footer>
        </fieldset>
      </form>
    </>
  );
}
