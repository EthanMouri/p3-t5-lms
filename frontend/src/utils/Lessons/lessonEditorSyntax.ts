/** @file Converts Prism tokens into text ranges that Tiptap can color safely. */

import Prism from "./lessonPrism";
import type { Node as ProseMirrorNode } from "@tiptap/pm/model";
import { normalizeLessonEditorLanguage } from "./lessonEditorOptions";

/** One colored text range, with an optional ID shared by matching brackets. */
export type LessonSyntaxRange = {
  from: number;
  to: number;
  attributes: Record<string, string>;
  bracket?: string;
  pairId?: string;
};

/** Walks nested Prism tokens while retaining their exact positions in the source. */
function collectTokens(
  stream: Prism.TokenStream,
  from: number,
  ranges: LessonSyntaxRange[],
): number {
  if (typeof stream === "string") return from + stream.length;
  if (Array.isArray(stream)) {
    return stream.reduce(
      (position, token) => collectTokens(token, position, ranges),
      from,
    );
  }
  const aliases =
    typeof stream.alias === "string" ? [stream.alias] : (stream.alias ?? []);
  const range: LessonSyntaxRange = {
    from,
    to: from,
    attributes: { class: ["token", stream.type, ...aliases].join(" ") },
  };
  ranges.push(range);
  range.to = collectTokens(stream.content, from, ranges);
  if (stream.type === "punctuation" && typeof stream.content === "string") {
    const symbol = stream.content === "${" ? "{" : stream.content;
    if (["(", ")", "[", "]", "{", "}"].includes(symbol)) range.bracket = symbol;
  }
  return range.to;
}

/** Gives matched brackets the same rainbow level and hover-pair identifier. */
function addBracketPairs(ranges: LessonSyntaxRange[]) {
  const openings = ["(", "[", "{"];
  const closings = [")", "]", "}"];
  const names = ["round", "square", "curly"];
  const stack: { range: LessonSyntaxRange; symbol: string; depth: number }[] =
    [];
  for (const range of ranges) {
    const symbol = range.bracket;
    if (!symbol) continue;
    const openingIndex = openings.indexOf(symbol);
    let depth = stack.length;
    if (openingIndex >= 0) {
      stack.push({ range, symbol, depth });
    } else {
      const expected = openings[closings.indexOf(symbol)];
      const index = stack.findLastIndex((entry) => entry.symbol === expected);
      if (index >= 0) {
        const opening = stack[index];
        depth = opening.depth;
        range.pairId =
          opening.range.pairId = `lesson-brace-${opening.range.from}`;
        opening.range.attributes["data-lesson-brace-pair"] = range.pairId;
        range.attributes["data-lesson-brace-pair"] = range.pairId;
        stack.splice(index);
      } else depth = Math.max(0, depth - 1);
    }
    const typeIndex =
      openingIndex >= 0 ? openingIndex : closings.indexOf(symbol);
    range.attributes.class += ` brace-${names[typeIndex]} brace-${openingIndex >= 0 ? "open" : "close"} brace-level-${(depth % 12) + 1}`;
  }
}

/** Tokenizes one fragment without replacing its text or inserting live HTML. */
function highlightFragment(
  text: string,
  from: number,
  language: unknown,
): LessonSyntaxRange[] {
  const grammar = Prism.languages[normalizeLessonEditorLanguage(language)];
  const ranges: LessonSyntaxRange[] = [];
  collectTokens(Prism.tokenize(text, grammar), from, ranges);
  addBracketPairs(ranges);
  return ranges.filter((range) => range.to > range.from);
}

/** Finds code blocks and inline code marks, then builds their highlighting ranges. */
export function getLessonSyntaxRanges(
  document: ProseMirrorNode,
): LessonSyntaxRange[] {
  const ranges: LessonSyntaxRange[] = [];
  document.descendants((node, position) => {
    if (node.type.name === "codeBlock") {
      ranges.push(
        ...highlightFragment(
          node.textContent,
          position + 1,
          node.attrs.language,
        ),
      );
      return false;
    }
    const code =
      node.isText && node.marks.find((mark) => mark.type.name === "code");
    if (code)
      ranges.push(
        ...highlightFragment(node.text ?? "", position, code.attrs.language),
      );
  });
  return ranges;
}
