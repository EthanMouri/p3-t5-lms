/** @file Collects a link or image URL without requiring HTML or custom tags. */

import { useId, useState } from "react";
import type { FormEvent } from "react";
import type { Editor } from "@tiptap/react";
import { getImageUrl } from "../../../utils/image";
import { getLessonLinkUrl } from "../../../utils/Lessons/lessonEditorExtensions";

/** The editor selection is retained while this short URL form is open. */
type LessonEditorInsertPanelProps = {
  editor: Editor;
  kind: "link" | "image";
  onClose: () => void;
};

/** Validates the entered address, then asks Tiptap to insert a link or block image. */
export default function LessonEditorInsertPanel({
  editor,
  kind,
  onClose,
}: LessonEditorInsertPanelProps) {
  const isImage = kind === "image";
  const id = useId();
  const [url, setUrl] = useState<string>(() =>
    isImage ? "" : (editor.getAttributes("link").href ?? ""),
  );
  const [alt, setAlt] = useState("");
  const [error, setError] = useState("");

  /** Changes the document only after the form fields pass validation. */
  function insertContent(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const normalizedUrl = isImage ? getImageUrl(url) : getLessonLinkUrl(url);
    if (!normalizedUrl) {
      setError(
        isImage
          ? "Enter a complete HTTPS image URL, such as https://example.com/diagram.png."
          : "Enter a complete web URL starting with https:// or http://.",
      );
      return;
    }
    if (isImage && !alt.trim()) {
      setError("Add a short description of the image.");
      return;
    }

    if (isImage) {
      editor
        .chain()
        .focus()
        .setImage({ src: normalizedUrl, alt: alt.trim() })
        .run();
    } else if (editor.state.selection.empty && !editor.isActive("link")) {
      // With no selected words, insert the URL itself as a clickable label.
      editor
        .chain()
        .focus()
        .insertContent({
          type: "text",
          text: normalizedUrl,
          marks: [{ type: "link", attrs: { href: normalizedUrl } }],
        })
        .run();
    } else {
      editor
        .chain()
        .focus()
        .extendMarkRange("link")
        .setLink({ href: normalizedUrl })
        .run();
    }
    onClose();
  }

  return (
    <form
      className="lesson-editor__insert-panel"
      aria-label={isImage ? "Insert image" : "Insert link"}
      onSubmit={insertContent}
      onKeyDown={(event) => {
        if (event.key === "Escape") {
          event.preventDefault();
          onClose();
          editor.commands.focus();
        }
      }}
    >
      <div className="lesson-editor__field">
        <label htmlFor={`${id}-url`}>
          {isImage ? "Image URL" : "Link URL"}
        </label>
        <input
          autoFocus
          id={`${id}-url`}
          type="text"
          inputMode="url"
          value={url}
          onChange={(event) => {
            setUrl(event.target.value);
            setError("");
          }}
          placeholder="https://example.com/..."
          aria-describedby={error ? `${id}-error` : undefined}
        />
      </div>
      {isImage && (
        <div className="lesson-editor__field">
          <label htmlFor={`${id}-alt`}>Image description</label>
          <input
            id={`${id}-alt`}
            value={alt}
            onChange={(event) => {
              setAlt(event.target.value);
              setError("");
            }}
            placeholder="What does the diagram show?"
          />
        </div>
      )}
      <div className="lesson-editor__panel-actions">
        <button className="lesson-editor__action" type="submit">
          {isImage ? "Insert image" : "Apply link"}
        </button>
        <button
          className="lesson-editor__action lesson-editor__action--danger"
          type="button"
          onClick={() => {
            onClose();
            editor.commands.focus();
          }}
        >
          Cancel
        </button>
      </div>
      {isImage && (
        <p className="lesson-editor__panel-note">
          Use a direct image address, rather than a Google search or
          sharing-page address. The image will appear on its own line.
        </p>
      )}
      {error && (
        <p id={`${id}-error`} className="lesson-editor__error" role="alert">
          {error}
        </p>
      )}
    </form>
  );
}
