/** @file Adds Prism colors using Tiptap decorations, preserving normal editing. */

import { Extension } from "@tiptap/core";
import { Plugin, PluginKey } from "@tiptap/pm/state";
import { Decoration, DecorationSet } from "@tiptap/pm/view";
import type { EditorView } from "@tiptap/pm/view";
import type { Node as ProseMirrorNode } from "@tiptap/pm/model";
import { getLessonSyntaxRanges } from "./lessonEditorSyntax";
import type { LessonSyntaxRange } from "./lessonEditorSyntax";

/** Cached colors are rebuilt for document changes, not ordinary cursor movement. */
type HighlightState = {
  ranges: LessonSyntaxRange[];
  decorations: DecorationSet;
  hoveredPair: string | null;
};
const key = new PluginKey<HighlightState>("lessonSyntaxColors");

/** Builds temporary colored spans; these spans are never saved in lesson JSON. */
function decorate(
  document: ProseMirrorNode,
  ranges: LessonSyntaxRange[],
  hoveredPair: string | null,
) {
  return DecorationSet.create(
    document,
    ranges.map((range) =>
      Decoration.inline(range.from, range.to, {
        ...range.attributes,
        class:
          range.attributes.class +
          (range.pairId && range.pairId === hoveredPair ? " brace-hover" : ""),
      }),
    ),
  );
}

/** Changes bracket hover colors without adding an undo-history entry. */
function updateHoveredPair(view: EditorView, pair: string | null) {
  if (key.getState(view.state)?.hoveredPair === pair) return;
  view.dispatch(
    view.state.tr.setMeta(key, pair).setMeta("addToHistory", false),
  );
}

/** Keeps all text and selection changes under ProseMirror's control. */
export const LessonEditorHighlighting = Extension.create({
  name: "lessonSyntaxColors",
  addProseMirrorPlugins() {
    return [
      new Plugin<HighlightState>({
        key,
        state: {
          init: (_, state) => {
            const ranges = getLessonSyntaxRanges(state.doc);
            return {
              ranges,
              decorations: decorate(state.doc, ranges, null),
              hoveredPair: null,
            };
          },
          apply: (transaction, previous) => {
            const hover = transaction.getMeta(key) as string | null | undefined;
            if (!transaction.docChanged && hover === undefined) return previous;
            const ranges = transaction.docChanged
              ? getLessonSyntaxRanges(transaction.doc)
              : previous.ranges;
            const hoveredPair = transaction.docChanged ? null : (hover ?? null);
            return {
              ranges,
              decorations: decorate(transaction.doc, ranges, hoveredPair),
              hoveredPair,
            };
          },
        },
        props: {
          decorations: (state) =>
            key.getState(state)?.decorations ?? DecorationSet.empty,
          handleDOMEvents: {
            mouseover: (view, event) => {
              const target =
                event.target instanceof Element
                  ? event.target.closest("[data-lesson-brace-pair]")
                  : null;
              updateHoveredPair(
                view,
                target?.getAttribute("data-lesson-brace-pair") ?? null,
              );
              return false;
            },
            mouseout: (view, event) => {
              const target =
                event.relatedTarget instanceof Element
                  ? event.relatedTarget.closest("[data-lesson-brace-pair]")
                  : null;
              updateHoveredPair(
                view,
                target?.getAttribute("data-lesson-brace-pair") ?? null,
              );
              return false;
            },
          },
        },
      }),
    ];
  },
});
