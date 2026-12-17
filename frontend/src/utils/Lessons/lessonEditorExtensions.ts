/** @file Configures the formatting features allowed inside a lesson editor. */

import StarterKit from "@tiptap/starter-kit";
import Image from "@tiptap/extension-image";
import { TableKit } from "@tiptap/extension-table";
import { getImageUrl } from "../image";
import {
  LessonEditorCode,
  LessonEditorInlineCode,
} from "./lessonEditorCodeExtensions";
import { LessonEditorHighlighting } from "./lessonEditorHighlighting";

/** Accepts complete web links, excluding executable URLs and embedded credentials. */
export function getLessonLinkUrl(value: string): string | null {
  try {
    const url = new URL(value.trim());
    if (
      !["https:", "http:"].includes(url.protocol) ||
      url.username ||
      url.password
    ) {
      return null;
    }
    return url.href;
  } catch {
    return null;
  }
}

/** Applies the existing HTTPS image check when images are pasted from other pages. */
const LessonImage = Image.extend({
  parseHTML() {
    return [
      {
        tag: "img[src]",
        getAttrs: (element) =>
          getImageUrl(element.getAttribute("src") ?? "") ? null : false,
      },
    ];
  },
});

/** Shares allowed document features between the editor and the student renderer. */
export function createLessonEditorExtensions() {
  return [
    StarterKit.configure({
      heading: { levels: [2, 3] },
      code: false,
      codeBlock: false,
      link: {
        openOnClick: false,
        autolink: false,
        linkOnPaste: false,
        isAllowedUri: (url) => getLessonLinkUrl(url) !== null,
        HTMLAttributes: { target: "_blank", rel: "noopener noreferrer" },
      },
    }),
    LessonEditorCode.configure({
      defaultLanguage: "java",
      enableTabIndentation: true,
      tabSize: 4,
    }),
    LessonEditorInlineCode,
    LessonEditorHighlighting,
    TableKit.configure({ table: { resizable: false } }),
    LessonImage.configure({ inline: false, allowBase64: false }),
  ];
}
