/** @file Groups an implementation's rich explanation, diagrams, and code in one section. */

import { LuCode } from "react-icons/lu";
import type { Lesson } from "../../interfaces/Lessons/Lesson";
import LessonReadingSection from "./LessonReadingSection";

/** Uses the same implementation field supplied to LessonView. */
type LessonImplementationSectionProps = {
  implementation: Lesson["implementation"];
};

/** Keeps the named section component while allowing any ordered mix of rich content. */
export default function LessonImplementationSection({
  implementation,
}: LessonImplementationSectionProps) {
  return (
    <LessonReadingSection
      title="Implementation"
      icon={<LuCode />}
      content={implementation}
    />
  );
}
