/** @file Displays a rich lesson document directly inside a collapsible section. */

import type { ReactNode } from "react";
import CollapsibleLessonSection from "./CollapsibleLessonSection";
import LessonContentRenderer from "./LessonContentRenderer";
import type { LessonContent } from "../../interfaces/Lessons/LessonContent";
import { hasLessonContent } from "../../utils/Lessons/hasLessonContent";

/** The section's heading, icon, and optional reading content. */
type LessonReadingSectionProps = {
  title: string;
  icon: ReactNode;
  content?: LessonContent;
};

/** Displays a reading section, or nothing when its content is missing or blank. */
export default function LessonReadingSection({
  title,
  icon,
  content,
}: LessonReadingSectionProps) {
  if (!hasLessonContent(content)) return null;

  return (
    <CollapsibleLessonSection title={title} icon={icon}>
      <LessonContentRenderer content={content} />
    </CollapsibleLessonSection>
  );
}
