/** @file Provides one accessible, collapsible section of a lesson. */

import type { ReactNode } from 'react';
import { LuChevronDown } from 'react-icons/lu';

/** The heading, icon, and content displayed in the section. */
type CollapsibleLessonSectionProps = {
  title: string;
  icon: ReactNode;
  children: ReactNode;
  onToggle?: (open: boolean) => void;
};

/**
 * Displays a section that starts closed and opens when its heading is selected.
 * Native details/summary elements handle the open state and keyboard controls.
 */
export default function CollapsibleLessonSection({
  title,
  icon,
  children,
  onToggle,
}: CollapsibleLessonSectionProps) {
  return (
    <details className="lesson-accordion" onToggle={(event) => onToggle?.(event.currentTarget.open)}>
      <summary className="lesson-accordion__summary">
        <h2 className="lesson-accordion__heading">
          <span className="lesson-accordion__icon" aria-hidden="true">
            {icon}
          </span>
          <span className="lesson-accordion__title">{title}</span>
        </h2>
        <span className="lesson-accordion__arrow" aria-hidden="true">
          <LuChevronDown className="lesson-accordion__chevron" />
        </span>
      </summary>
      <div className="lesson-accordion__body">{children}</div>
    </details>
  );
}
