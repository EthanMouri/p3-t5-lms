/** @file Displays one rich lesson document, replacing the old custom diagram parser. */

import type { LessonContent } from "../../interfaces/Lessons/LessonContent";
import { hasLessonContent } from "../../utils/Lessons/hasLessonContent";
import LessonRichTextView from "./LessonRichTextView";

/** Content supplied by a lesson section; no HTML or custom text tags are needed. */
type LessonContentRendererProps = { content?: LessonContent };

/** Hides empty documents and renders the remaining content without an outer frame. */
export default function LessonContentRenderer({
  content,
}: LessonContentRendererProps) {
  if (!content || !hasLessonContent(content)) return null;
  return <LessonRichTextView content={content} />;
}
