/** @file Displays non-editable inline code with the selected language's colors. */

import { useEffect, useRef } from "react";
import Prism from "../../utils/Lessons/lessonPrism";
import { normalizeLessonEditorLanguage } from "../../utils/Lessons/lessonEditorOptions";

/** Source text and the language stored on Tiptap's inline code mark. */
type LessonInlineCodeProps = { code: string; language?: string };

/** Lets Prism manage this read-only leaf element; React does not render its tokens. */
export default function LessonInlineCode({
  code,
  language,
}: LessonInlineCodeProps) {
  const codeRef = useRef<HTMLElement>(null);
  const selectedLanguage = normalizeLessonEditorLanguage(language);

  useEffect(() => {
    const element = codeRef.current;
    if (!element) return;
    element.textContent = code;
    Prism.highlightElement(element);
  }, [code, selectedLanguage]);

  return (
    <code
      ref={codeRef}
      className={`language-${selectedLanguage}`}
      data-language={selectedLanguage}
    />
  );
}
