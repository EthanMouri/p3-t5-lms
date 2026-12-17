/** @file Offers a keyboard/touch alternative to dragging a lesson between modules. */
import { useState } from "react";
import type {
  CourseModule,
  CourseModuleId,
} from "../../interfaces/Modules/CourseModule";

type Props = {
  title: string;
  destinations: Pick<CourseModule, "id" | "name">[];
  disabled: boolean;
  onMove: (moduleId: CourseModuleId) => void;
};
/** Keeps the destination choice local; the service owns the actual move. */
export default function LessonMoveMenu({
  title,
  destinations,
  disabled,
  onMove,
}: Props) {
  const [open, setOpen] = useState(false);
  const [target, setTarget] = useState("");
  return (
    <div className={`learning-move-menu ${open ? "is-open" : ""}`}>
      <button
        type="button"
        className="learning-button learning-button--secondary learning-button--small learning-button--row-action"
        aria-label={`Move ${title} to another module`}
        aria-expanded={open}
        disabled={disabled}
        onClick={() => setOpen((value) => !value)}
      >
        Move
      </button>
      {open && (
        <div className="learning-move-menu__panel">
          <label>
            Destination module
            <select
              aria-label={`Destination for ${title}`}
              value={target}
              onChange={(event) => setTarget(event.target.value)}
            >
              <option value="">Choose a module</option>
              {destinations.map((module) => (
                <option key={module.id} value={String(module.id)}>
                  {module.name}
                </option>
              ))}
            </select>
          </label>
          <button
            type="button"
            className="learning-button learning-button--small"
            disabled={!target || disabled}
            onClick={() => {
              const module = destinations.find(
                (module) => String(module.id) === target,
              );
              if (module) {
                onMove(module.id);
                setOpen(false);
              }
            }}
          >
            Move content
          </button>
          <button
            type="button"
            className="learning-button learning-button--danger learning-button--small"
            onClick={() => setOpen(false)}
          >
            Cancel move
          </button>
        </div>
      )}
    </div>
  );
}
