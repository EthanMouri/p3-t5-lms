/** @file Provides a reusable rich text editor without fetching or saving lessons. */

import { useMemo } from "react";
import { EditorContent, useEditor } from "@tiptap/react";
import type { JSONContent } from "@tiptap/core";
import { createLessonEditorExtensions } from "../../../utils/Lessons/lessonEditorExtensions";
import LessonEditorToolbar from "./LessonEditorToolbar";
import "../../../styles/Lessons/LessonRichTextContent.css";
import "../../../styles/Lessons/LessonRichTextEditor.css";
import "../../../styles/Lessons/LessonEditorSyntax.css";

/** Initial document and the callback that receives each updated JSON document. */
type LessonRichTextEditorProps = {
  initialContent: JSONContent;
  label?: string;
  onChange: (content: JSONContent) => void;
};

/**
 * Lets Tiptap manage text selection and formatting, then reports JSON to its parent.
 * initialContent is read when this editor mounts. A new React key loads another draft.
 * Syntax colors are decorations, so Tiptap keeps control of editable text.
 */
export default function LessonRichTextEditor({
  initialContent,
  label = "Lesson content",
  onChange,
}: LessonRichTextEditorProps) {
  const extensions = useMemo(() => createLessonEditorExtensions(), []);
  const editor = useEditor({
    extensions,
    content: initialContent,
    editorProps: {
      attributes: {
        class: "lesson-rich-content lesson-editor__document",
        role: "textbox",
        "aria-multiline": "true",
        "aria-label": label,
        spellcheck: "true",
      },
    },
    onUpdate: ({ editor }) => onChange(editor.getJSON()),
  });

  if (!editor) return <p role="status">Loading lesson editor…</p>;

  return (
    <div className="lesson-editor rainbow-braces">
      <LessonEditorToolbar editor={editor} />
      <EditorContent editor={editor} />
    </div>
  );
}
