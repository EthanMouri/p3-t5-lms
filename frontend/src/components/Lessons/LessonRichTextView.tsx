/** @file Renders a saved rich document as student content without creating an editor. */

import { useMemo } from "react";
import type { JSONContent } from "@tiptap/core";
import { renderToReactElement } from "@tiptap/static-renderer/pm/react";
import {
  createLessonEditorExtensions,
  getLessonLinkUrl,
} from "../../utils/Lessons/lessonEditorExtensions";
import { normalizeLessonEditorLanguage } from "../../utils/Lessons/lessonEditorOptions";
import { getImageUrl } from "../../utils/image";
import LessonCodeBlock from "./LessonCodeBlock";
import LessonInlineCode from "./LessonInlineCode";
import "../../styles/Lessons/LessonRichTextContent.css";
import "../../styles/Lessons/LessonSyntaxColors.css";
import "../../styles/Lessons/LessonRichTextView.css";

/** The same structured JSON document returned by the lesson editor. */
type LessonRichTextViewProps = { content: JSONContent };

/**
 * Uses Tiptap's schema to render normal text formatting, lists, quotes, and tables.
 * Custom mappings display code with Prism and check image/link addresses.
 * This component has no toolbar, editable area, save behavior, or network calls.
 */
export default function LessonRichTextView({
  content,
}: LessonRichTextViewProps) {
  const extensions = useMemo(() => createLessonEditorExtensions(), []);
  let rendered;
  try {
    rendered = renderToReactElement({
      content,
      extensions,
      options: {
        nodeMapping: {
          codeBlock: ({ node }) => (
            <LessonCodeBlock
              code={node.textContent}
              language={normalizeLessonEditorLanguage(node.attrs.language)}
            />
          ),
          image: ({ node }) => {
            const url = getImageUrl(
              typeof node.attrs.src === "string" ? node.attrs.src : "",
            );
            return url ? (
              <img
                src={url}
                alt={typeof node.attrs.alt === "string" ? node.attrs.alt : ""}
                loading="lazy"
                decoding="async"
              />
            ) : null;
          },
        },
        markMapping: {
          code: ({ node, mark }) => (
            <LessonInlineCode
              code={node.textContent}
              language={mark.attrs.language}
            />
          ),
          link: ({ mark, children }) => {
            const url = getLessonLinkUrl(
              typeof mark.attrs.href === "string" ? mark.attrs.href : "",
            );
            return url ? (
              <a href={url} target="_blank" rel="noopener noreferrer">
                {children}
              </a>
            ) : (
              <>{children}</>
            );
          },
        },
      },
    });
  } catch {
    // A future API response can be malformed; keep the surrounding page available.
    return (
      <p className="lesson-rich-view__error" role="alert">
        This lesson content could not be displayed.
      </p>
    );
  }
  return (
    <div className="lesson-rich-content lesson-rich-view rainbow-braces">
      {rendered}
    </div>
  );
}
