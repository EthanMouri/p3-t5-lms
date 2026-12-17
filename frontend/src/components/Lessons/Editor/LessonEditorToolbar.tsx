/** @file Connects formatting buttons and menus to Tiptap's editing commands. */

import { useState } from "react";
import { useEditorState } from "@tiptap/react";
import type { Editor } from "@tiptap/react";
import {
  LuBold,
  LuItalic,
  LuUnderline,
  LuStrikethrough,
  LuList,
  LuListOrdered,
  LuQuote,
  LuCode,
  LuLink,
  LuUnlink,
  LuImage,
  LuTable,
  LuUndo2,
  LuRedo2,
  LuMinus,
} from "react-icons/lu";
import {
  lessonEditorLanguages,
  normalizeLessonEditorLanguage,
} from "../../../utils/Lessons/lessonEditorOptions";
import LessonEditorToolbarButton from "./LessonEditorToolbarButton";
import LessonEditorInsertPanel from "./LessonEditorInsertPanel";
import LessonToolbarOverflow from "./LessonToolbarOverflow";

/** The Tiptap instance shared with the editable document. */
type LessonEditorToolbarProps = { editor: Editor };

/** Reads the selection state so pressed buttons and menus follow the cursor. */
export default function LessonEditorToolbar({
  editor,
}: LessonEditorToolbarProps) {
  const [insertPanel, setInsertPanel] = useState<"link" | "image" | null>(null);
  const state = useEditorState({
    editor,
    selector: ({ editor }) => ({
      bold: editor.isActive("bold"),
      italic: editor.isActive("italic"),
      underline: editor.isActive("underline"),
      strike: editor.isActive("strike"),
      bulletList: editor.isActive("bulletList"),
      orderedList: editor.isActive("orderedList"),
      blockquote: editor.isActive("blockquote"),
      codeBlock: editor.isActive("codeBlock"),
      inlineCode: editor.isActive("code"),
      link: editor.isActive("link"),
      table: editor.isActive("table"),
      block: editor.isActive("heading", { level: 2 })
        ? "h2"
        : editor.isActive("heading", { level: 3 })
          ? "h3"
          : "paragraph",
      inlineLanguage: normalizeLessonEditorLanguage(
        editor.getAttributes("code").language,
      ),
      canUndo: editor.can().undo(),
      canRedo: editor.can().redo(),
    }),
  });

  return (
    <>
      <LessonToolbarOverflow>
        <div
          className="lesson-editor__tool-group"
          role="group"
          aria-label="History"
        >
          <LessonEditorToolbarButton
            label="Undo"
            disabled={!state.canUndo}
            onClick={() => editor.chain().focus().undo().run()}
          >
            <LuUndo2 aria-hidden="true" />
          </LessonEditorToolbarButton>
          <LessonEditorToolbarButton
            label="Redo"
            disabled={!state.canRedo}
            onClick={() => editor.chain().focus().redo().run()}
          >
            <LuRedo2 aria-hidden="true" />
          </LessonEditorToolbarButton>
        </div>
        <label className="lesson-editor__select-label">
          <span className="lesson-toolbar-label">Text style</span>
          <select
            aria-label="Text style"
            value={state.block}
            disabled={state.codeBlock}
            onChange={(event) => {
              const value = event.target.value;
              if (value === "paragraph")
                editor.chain().focus().setParagraph().run();
              else
                editor
                  .chain()
                  .focus()
                  .setHeading({ level: value === "h2" ? 2 : 3 })
                  .run();
            }}
          >
            <option value="paragraph">Paragraph</option>
            <option value="h2">Heading</option>
            <option value="h3">Subheading</option>
          </select>
        </label>
        {state.inlineCode ? (
          <label className="lesson-editor__select-label">
            <span className="lesson-toolbar-label">Inline code language</span>
            <select
              aria-label="Inline code language"
              value={state.inlineLanguage}
              onChange={(event) =>
                editor
                  .chain()
                  .focus()
                  .setLessonInlineCodeLanguage(
                    normalizeLessonEditorLanguage(event.target.value),
                  )
                  .run()
              }
            >
              {lessonEditorLanguages.map((language) => (
                <option key={language.value} value={language.value}>
                  {language.label}
                </option>
              ))}
            </select>
          </label>
        ) : (
          <div
            className="lesson-editor__tool-group"
            role="group"
            aria-label="Text formatting"
          >
            <LessonEditorToolbarButton
              label="Bold"
              active={state.bold}
              disabled={state.codeBlock}
              onClick={() => editor.chain().focus().toggleBold().run()}
            >
              <LuBold aria-hidden="true" />
            </LessonEditorToolbarButton>
            <LessonEditorToolbarButton
              label="Italic"
              active={state.italic}
              disabled={state.codeBlock}
              onClick={() => editor.chain().focus().toggleItalic().run()}
            >
              <LuItalic aria-hidden="true" />
            </LessonEditorToolbarButton>
            <LessonEditorToolbarButton
              label="Underline"
              active={state.underline}
              disabled={state.codeBlock}
              onClick={() => editor.chain().focus().toggleUnderline().run()}
            >
              <LuUnderline aria-hidden="true" />
            </LessonEditorToolbarButton>
            <LessonEditorToolbarButton
              label="Strikethrough"
              active={state.strike}
              disabled={state.codeBlock}
              onClick={() => editor.chain().focus().toggleStrike().run()}
            >
              <LuStrikethrough aria-hidden="true" />
            </LessonEditorToolbarButton>
          </div>
        )}
        <div
          className="lesson-editor__tool-group"
          role="group"
          aria-label="Inline code formatting"
        >
          <LessonEditorToolbarButton
            label="Inline code"
            active={state.inlineCode}
            disabled={state.codeBlock}
            onClick={() => editor.chain().focus().toggleCode().run()}
          >
            <span aria-hidden="true">&lt;/&gt;</span>
          </LessonEditorToolbarButton>
        </div>
        <div
          className="lesson-editor__tool-group"
          role="group"
          aria-label="Lists and blocks"
        >
          <LessonEditorToolbarButton
            label="Bullet list"
            active={state.bulletList}
            disabled={state.codeBlock}
            onClick={() => editor.chain().focus().toggleBulletList().run()}
          >
            <LuList aria-hidden="true" />
          </LessonEditorToolbarButton>
          <LessonEditorToolbarButton
            label="Numbered list"
            active={state.orderedList}
            disabled={state.codeBlock}
            onClick={() => editor.chain().focus().toggleOrderedList().run()}
          >
            <LuListOrdered aria-hidden="true" />
          </LessonEditorToolbarButton>
          <LessonEditorToolbarButton
            label="Block quote"
            active={state.blockquote}
            disabled={state.codeBlock}
            onClick={() => editor.chain().focus().toggleBlockquote().run()}
          >
            <LuQuote aria-hidden="true" />
          </LessonEditorToolbarButton>
          <LessonEditorToolbarButton
            label="Code block"
            active={state.codeBlock}
            onClick={() =>
              editor.chain().focus().toggleCodeBlock({ language: "java" }).run()
            }
          >
            <LuCode aria-hidden="true" />
          </LessonEditorToolbarButton>
          <LessonEditorToolbarButton
            label="Horizontal divider"
            disabled={state.codeBlock}
            onClick={() => editor.chain().focus().setHorizontalRule().run()}
          >
            <LuMinus aria-hidden="true" />
          </LessonEditorToolbarButton>
        </div>
        <div
          className="lesson-editor__tool-group"
          role="group"
          aria-label="Links and media"
        >
          <LessonEditorToolbarButton
            label="Add or edit link"
            active={state.link}
            disabled={state.codeBlock}
            onClick={() =>
              setInsertPanel((value) => (value === "link" ? null : "link"))
            }
          >
            <LuLink aria-hidden="true" />
          </LessonEditorToolbarButton>
          <LessonEditorToolbarButton
            label="Remove link"
            disabled={!state.link}
            onClick={() =>
              editor.chain().focus().extendMarkRange("link").unsetLink().run()
            }
          >
            <LuUnlink aria-hidden="true" />
          </LessonEditorToolbarButton>
          <LessonEditorToolbarButton
            label="Add image"
            disabled={state.codeBlock}
            onClick={() =>
              setInsertPanel((value) => (value === "image" ? null : "image"))
            }
          >
            <LuImage aria-hidden="true" />
          </LessonEditorToolbarButton>
          <LessonEditorToolbarButton
            label="Insert table"
            disabled={state.codeBlock || state.table}
            onClick={() =>
              editor
                .chain()
                .focus()
                .insertTable({ rows: 3, cols: 3, withHeaderRow: true })
                .run()
            }
          >
            <LuTable aria-hidden="true" />
          </LessonEditorToolbarButton>
        </div>
      </LessonToolbarOverflow>
      {state.table && (
        <div
          className="lesson-editor__context-tools"
          role="group"
          aria-label="Table tools"
        >
          <span className="lesson-editor__context-title">Table</span>
          <button
            type="button"
            onClick={() => editor.chain().focus().addRowAfter().run()}
          >
            Add row
          </button>
          <button
            type="button"
            onClick={() => editor.chain().focus().addColumnAfter().run()}
          >
            Add column
          </button>
          <button
            type="button"
            onClick={() => editor.chain().focus().deleteRow().run()}
          >
            Delete row
          </button>
          <button
            type="button"
            onClick={() => editor.chain().focus().deleteColumn().run()}
          >
            Delete column
          </button>
          <button
            type="button"
            onClick={() => editor.chain().focus().toggleHeaderRow().run()}
          >
            Toggle header row
          </button>
          <button
            type="button"
            onClick={() => editor.chain().focus().deleteTable().run()}
          >
            Delete table
          </button>
        </div>
      )}
      {insertPanel && (
        <LessonEditorInsertPanel
          key={insertPanel}
          editor={editor}
          kind={insertPanel}
          onClose={() => setInsertPanel(null)}
        />
      )}
    </>
  );
}
