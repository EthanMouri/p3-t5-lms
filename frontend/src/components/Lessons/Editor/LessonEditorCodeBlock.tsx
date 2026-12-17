/** @file Displays an editable code block with its own language menu and line numbers. */

import { NodeViewContent, NodeViewWrapper } from "@tiptap/react";
import type { NodeViewProps } from "@tiptap/react";
import { lessonEditorLanguages, normalizeLessonEditorLanguage } from "../../../utils/Lessons/lessonEditorOptions";

/** Tiptap owns the code text; React renders only the surrounding code controls. */
export default function LessonEditorCodeBlock({
  node,
  updateAttributes,
}: NodeViewProps) {
  const language = normalizeLessonEditorLanguage(node.attrs.language);
  const lineCount = node.textContent.split("\n").length;
  return (
    <NodeViewWrapper className="lesson-editor-code rainbow-braces">
      <div className="lesson-editor-code__header" contentEditable={false}>
        <label className="lesson-editor__select-label">
          Language
          <select
            aria-label="Code block language"
            value={language}
            onChange={(event) =>
              updateAttributes({ language: event.target.value })
            }
          >
            {lessonEditorLanguages.map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </select>
        </label>
        <span>Code example</span>
      </div>
      <div className="lesson-editor-code__body">
        <ol
          className="lesson-editor-code__numbers"
          contentEditable={false}
          aria-hidden="true"
        >
          {Array.from({ length: lineCount }, (_, index) => (
            <li key={index}>{index + 1}</li>
          ))}
        </ol>
        <NodeViewContent<"pre">
          as="pre"
          className={`language-${language}`}
          spellCheck={false}
        />
      </div>
    </NodeViewWrapper>
  );
}
