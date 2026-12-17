/** @file Supplies the code-language choices shown in the lesson editor toolbar. */

import type { LessonCodeLanguage } from "../../interfaces/Lessons/LessonCodeLanguage";

/** Uses the same language IDs as the existing Prism lesson code component. */
export const lessonEditorLanguages: {
  value: LessonCodeLanguage;
  label: string;
}[] = [
  { value: "java", label: "Java" },
  { value: "c", label: "C" },
  { value: "cpp", label: "C++" },
  { value: "csharp", label: "C#" },
  { value: "python", label: "Python" },
  { value: "javascript", label: "JavaScript" },
  { value: "typescript", label: "TypeScript" },
  { value: "html", label: "HTML" },
  { value: "css", label: "CSS" },
  { value: "nasm", label: "x86 Assembly (NASM)" },
  { value: "sql", label: "SQL" },
  { value: "bash", label: "Bash / shell commands" },
];

/** Keeps pasted or older code values within the supported language choices. */
export function normalizeLessonEditorLanguage(
  value: unknown,
): LessonCodeLanguage {
  return (
    lessonEditorLanguages.find((language) => language.value === value)?.value ??
    "java"
  );
}
