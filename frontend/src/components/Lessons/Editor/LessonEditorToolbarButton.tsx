/** @file Provides a labeled formatting button that preserves the text selection. */

import type { ReactNode } from "react";

/** The action, icon, and optional active state for one toolbar button. */
type LessonEditorToolbarButtonProps = {
  label: string;
  children: ReactNode;
  onClick: () => void;
  active?: boolean;
  disabled?: boolean;
};

/** Keeps mouse clicks from clearing the selection; keyboard activation also works. */
export default function LessonEditorToolbarButton({
  label,
  children,
  onClick,
  active,
  disabled = false,
}: LessonEditorToolbarButtonProps) {
  return (
    <button
      type="button"
      className="lesson-editor__tool"
      aria-label={label}
      title={label}
      aria-pressed={active}
      disabled={disabled}
      onMouseDown={(event) => event.preventDefault()}
      onClick={onClick}
    >
      {children}
    </button>
  );
}
