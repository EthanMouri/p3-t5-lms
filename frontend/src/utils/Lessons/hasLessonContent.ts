/** @file Checks rich content without treating an empty editor document as filled in. */

import type { LessonContent } from "../../interfaces/Lessons/LessonContent";
import { getImageUrl } from "../image";

/** Finds nonblank text or visible content, including an image-only optional section. */
export function hasLessonContent(content?: LessonContent): boolean {
  if (!content) return false;
  if (content.type === "image") {
    return (
      typeof content.attrs?.src === "string" &&
      getImageUrl(content.attrs.src) !== null
    );
  }
  if (content.type === "horizontalRule") return true;
  if (typeof content.text === "string" && content.text.trim()) return true;
  return content.content?.some((child) => hasLessonContent(child)) ?? false;
}
