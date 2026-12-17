/** @file Connects one named lesson section to the reusable rich text editor. */
import { useState } from "react";
import { LuBookOpen } from "react-icons/lu";
import type { LessonContent } from "../../../interfaces/Lessons/LessonContent";
import CollapsibleLessonSection from "../CollapsibleLessonSection";
import LessonRichTextEditor from "./LessonRichTextEditor";

type Props = {
  title: string;
  content: LessonContent;
  required?: boolean;
  enabled: boolean;
  onToggle: () => void;
  onChange: (content: LessonContent) => void;
};
/** Keeps optional content in the draft while its checkbox is off, so toggling does not erase typing. */
export default function LessonEditorSection({
  title,
  content,
  required,
  enabled,
  onToggle,
  onChange,
}: Props) {
  const [opened, setOpened] = useState(false);
  return (
    <section className="lesson-form__section">
      {!required && (
        <label className="lesson-form__toggle">
          <input type="checkbox" checked={enabled} onChange={onToggle} />
          Include {title.toLowerCase()}
        </label>
      )}
      <div hidden={!enabled}>
        <CollapsibleLessonSection
          title={required ? `${title} (required)` : title}
          icon={<LuBookOpen />}
          onToggle={(open) => { if (open) setOpened(true); }}
        >
          {opened && <LessonRichTextEditor
            label={`${title} content`}
            initialContent={content}
            onChange={onChange}
          />}
        </CollapsibleLessonSection>
      </div>
    </section>
  );
}
