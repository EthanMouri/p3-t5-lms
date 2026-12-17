/** @file Adds per-block controls and a language attribute to editable code. */

import Code from "@tiptap/extension-code";
import CodeBlock from "@tiptap/extension-code-block";
import { getMarkRange } from "@tiptap/core";
import { ReactNodeViewRenderer } from "@tiptap/react";
import type { LessonCodeLanguage } from "../../interfaces/Lessons/LessonCodeLanguage";
import LessonEditorCodeBlock from "../../components/Lessons/Editor/LessonEditorCodeBlock";
import { normalizeLessonEditorLanguage } from "./lessonEditorOptions";

declare module "@tiptap/core" {
  interface Commands<ReturnType> {
    lessonInlineCode: {
      /** Changes the current inline snippet's language without moving the cursor. */
      setLessonInlineCodeLanguage: (language: LessonCodeLanguage) => ReturnType;
    };
  }
}

/** Reuses Tiptap's code editing behavior, adding a React header and number gutter. */
export const LessonEditorCode = CodeBlock.extend({
  addNodeView() {
    return ReactNodeViewRenderer(LessonEditorCodeBlock, {
      contentDOMElementTag: "code",
    });
  },
});

/** Retains inline code's exclusive formatting and stores its language in its mark. */
export const LessonEditorInlineCode = Code.extend({
  addAttributes() {
    return {
      ...this.parent?.(),
      language: {
        default: "java",
        parseHTML: (element) =>
          normalizeLessonEditorLanguage(element.getAttribute("data-language")),
        renderHTML: (attributes) => ({
          "data-language": normalizeLessonEditorLanguage(attributes.language),
          class: `language-${normalizeLessonEditorLanguage(attributes.language)}`,
        }),
      },
    };
  },
  addCommands() {
    return {
      ...this.parent?.(),
      setLessonInlineCodeLanguage:
        (language) =>
        ({ state, tr, dispatch }) => {
          const range = getMarkRange(state.selection.$from, this.type);
          const mark = this.type.create({ language });
          if (dispatch) {
            if (range) tr.addMark(range.from, range.to, mark);
            if (state.selection.empty) tr.addStoredMark(mark);
          }
          return true;
        },
    };
  },
});
