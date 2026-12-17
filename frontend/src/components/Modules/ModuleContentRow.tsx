/** @file Displays a lesson/external link, with management controls only for managers. */
import { Link } from "react-router";
import {
  LuArrowDown,
  LuArrowUp,
  LuBookOpen,
  LuClipboardList,
  LuGripVertical,
  LuPencil,
  LuTrash2,
} from "react-icons/lu";
import type { DragEvent } from "react";
import type {
  CourseModule,
  CourseModuleId,
} from "../../interfaces/Modules/CourseModule";
import LessonMoveMenu from "./LessonMoveMenu";

type Props = {
  title: string;
  kind: string;
  href?: string;
  editHref?: string;
  status?: string;
  canManage: boolean;
  disabled: boolean;
  first: boolean;
  last: boolean;
  onMove: (direction: -1 | 1) => void;
  onDelete?: () => void;
  destinations: Pick<CourseModule, "id" | "name">[];
  onTransfer: (moduleId: CourseModuleId) => void;
  onDragStart: (event: DragEvent<HTMLButtonElement>) => void;
  onDragEnd: () => void;
};
/** The drag handle and move buttons affect only the ordered reference, not its document. */
export default function ModuleContentRow({
  title,
  kind,
  href,
  editHref,
  status,
  canManage,
  disabled,
  first,
  last,
  onMove,
  onDelete,
  destinations,
  onTransfer,
  onDragStart,
  onDragEnd,
}: Props) {
  return (
    <div className="learning-content-row">
      {canManage && (
        <button
          type="button"
          className="learning-drag-handle"
          draggable={!disabled}
          disabled={disabled}
          aria-label={`Drag ${title} to reorder`}
          title="Drag to reorder, or use the move buttons"
          onDragStart={onDragStart}
          onDragEnd={onDragEnd}
        >
          <LuGripVertical aria-hidden="true" />
        </button>
      )}
      <span className="learning-content-row__icon" aria-hidden="true">
        {kind === "lesson" ? <LuBookOpen /> : <LuClipboardList />}
      </span>
      <div className="learning-content-row__main">
        {href ? (
          <Link draggable={false} to={href}>
            {title}
          </Link>
        ) : (
          <span>{title}</span>
        )}
        <p className="learning-content-row__meta">
          <span>{kind}</span>
          {status && (
            <span className={`learning-content-row__status learning-content-row__status--${status.toLowerCase().replaceAll(" ", "-")}`}>{status}</span>
          )}
        </p>
      </div>
      {canManage && (
        <div className="learning-content-row__actions">
          <button
            type="button"
            className="learning-order-button"
            aria-label={`Move ${title} up`}
            disabled={disabled || first}
            onClick={() => onMove(-1)}
          >
            <LuArrowUp aria-hidden="true" />
          </button>
          <button
            type="button"
            className="learning-order-button"
            aria-label={`Move ${title} down`}
            disabled={disabled || last}
            onClick={() => onMove(1)}
          >
            <LuArrowDown aria-hidden="true" />
          </button>
          {editHref && (
            <Link
              className="learning-button learning-button--secondary learning-button--small learning-button--row-action"
              to={editHref}
              aria-disabled={disabled}
              onClick={(event) => { if (disabled) event.preventDefault(); }}
            >
              <LuPencil aria-hidden="true" />
              Edit
            </Link>
          )}
          {editHref && destinations.length > 0 && (
            <LessonMoveMenu
              title={title}
              destinations={destinations}
              disabled={disabled}
              onMove={onTransfer}
            />
          )}
          {onDelete && (
            <button
              type="button"
              className="learning-button learning-button--danger learning-button--small learning-button--row-action"
              onClick={onDelete}
              disabled={disabled}
            >
              <LuTrash2 aria-hidden="true" />
              Delete {kind}
            </button>
          )}
        </div>
      )}
    </div>
  );
}
