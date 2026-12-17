/** @file Tests rich text editing and temporary JSON snapshots before API integration. */

import { useState } from "react";
import { Link } from "react-router";
import { LuArrowLeft, LuRotateCcw, LuSave } from "react-icons/lu";
import type { JSONContent } from "@tiptap/core";
import LessonRichTextView from "../../components/Lessons/LessonRichTextView";
import LessonRichTextEditor from "../../components/Lessons/Editor/LessonRichTextEditor";
import { sampleLessonEditorContent } from "../../data/sampleLessonEditorContent";
import "../../styles/Lessons/Temp_LessonEditorPage.css";

/**
 * Keeps a working document and a saved snapshot in React state for this visit only.
 * No API, database, browser storage, or existing lesson data is changed here.
 */
export default function Temp_LessonEditorPage() {
  const [initialContent, setInitialContent] = useState(
    sampleLessonEditorContent,
  );
  const [draft, setDraft] = useState(sampleLessonEditorContent);
  const [savedDraft, setSavedDraft] = useState<JSONContent | null>(null);
  const [editorVersion, setEditorVersion] = useState(0);
  const [view, setView] = useState<"edit" | "preview">("edit");
  const [status, setStatus] = useState(
    "Demo only. Saved drafts last until you refresh or leave this page.",
  );

  /** Receives the new document after each edit without writing to persistent storage. */
  function updateDraft(content: JSONContent) {
    setDraft(content);
    setStatus("You have changes that are not in the saved draft.");
  }

  /** Makes an independent JSON snapshot, as a future API save would do. */
  function saveDraft() {
    setSavedDraft(structuredClone(draft));
    setStatus(
      "Draft saved for this visit. Refreshing or leaving this page will clear it.",
    );
  }

  /** Remounts the editor with either the saved snapshot or the original example. */
  function loadDocument(content: JSONContent, message: string) {
    setInitialContent(content);
    setDraft(content);
    setEditorVersion((version) => version + 1);
    setStatus(message);
  }

  return (
    <main className="lesson-editor-demo">
      <nav
        className="lesson-editor-demo__navigation"
        aria-label="Editor demo navigation"
      >
        <div className="lesson-editor-demo__layout">
          <Link to="/lesson-preview">
            <LuArrowLeft aria-hidden="true" /> Back to example lesson
          </Link>
        </div>
      </nav>
      <div className="lesson-editor-demo__layout lesson-editor-demo__body">
        <div
          className="lesson-editor-demo__view-switch"
          role="group"
          aria-label="Content view"
        >
          <button
            type="button"
            aria-pressed={view === "edit"}
            onClick={() => setView("edit")}
          >
            Edit
          </button>
          <button
            type="button"
            aria-pressed={view === "preview"}
            onClick={() => setView("preview")}
          >
            Student preview
          </button>
        </div>
        <div hidden={view !== "edit"}>
          <LessonRichTextEditor
            key={editorVersion}
            initialContent={initialContent}
            onChange={updateDraft}
          />
        </div>
        {view === "preview" && (
          <section
            className="lesson-editor-demo__preview"
            aria-label="Student content preview"
          >
            <LessonRichTextView content={draft} />
          </section>
        )}
        <div className="lesson-editor-demo__actions">
          <button
            type="button"
            className="lesson-editor__action"
            onClick={saveDraft}
          >
            <LuSave aria-hidden="true" /> Save demo draft
          </button>
          <button
            type="button"
            className="lesson-editor__action lesson-editor__action--secondary"
            disabled={!savedDraft}
            onClick={() =>
              savedDraft &&
              loadDocument(
                savedDraft,
                "Saved draft loaded. It is still only saved for this visit.",
              )
            }
          >
            Reload saved draft
          </button>
          <button
            type="button"
            className="lesson-editor__action lesson-editor__action--secondary"
            onClick={() =>
              loadDocument(
                sampleLessonEditorContent,
                "Example restored. Your saved draft is still available for this visit.",
              )
            }
          >
            <LuRotateCcw aria-hidden="true" /> Restore example
          </button>
        </div>
        <p className="lesson-editor-demo__status" role="status">
          {status}
        </p>
        <details className="lesson-editor-demo__json">
          <summary>Inspect the saved document (optional)</summary>
          <p>
            This is the JSON the editor creates for us. Teachers do not need to
            write or edit it.
          </p>
          {savedDraft ? (
            <pre>{JSON.stringify(savedDraft, null, 2)}</pre>
          ) : (
            <p>Click Save demo draft to see a document snapshot here.</p>
          )}
        </details>
      </div>
    </main>
  );
}
