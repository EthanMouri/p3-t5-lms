/** @file Displays a database-backed module with its organization controls and drop targets. */
import { useState } from "react";
import type { DragEvent } from "react";
import { Link } from "react-router";
import {
  LuArrowDown,
  LuArrowUp,
  LuGripVertical,
  LuLayers,
  LuPencil,
  LuPlus,
  LuTrash2,
} from "react-icons/lu";
import type { PublishedCourseModule } from "../../interfaces/Modules/PublishedCourseModule";
import type { CourseContentDrag } from "../../interfaces/Modules/CourseContentDrag";
import { lessonEditorPath } from "../../features/learningContent/learningContent";
import { assessmentEditorPath } from "../../features/assessments/assessment";
import ModuleNameForm from "./ModuleNameForm";
import ModuleContentRow from "./ModuleContentRow";

type Props = {
  module: PublishedCourseModule;
  modules: PublishedCourseModule[];
  number: number;
  courseId: number;
  pending: boolean;
  first: boolean;
  last: boolean;
  drag: CourseContentDrag | null;
  onStartDrag: (
    event: DragEvent<HTMLButtonElement>,
    source: CourseContentDrag,
  ) => void;
  onEndDrag: () => void;
  onDropModule: () => void;
  onDropItem: (index: number) => void;
  onMoveModule: (direction: -1 | 1) => void;
  onRename: (name: string) => Promise<void>;
  onDeleteAssessment: (id: number, title: string) => void;
  onTransferAssessment: (id: number, target: string) => void;
  onDeleteModule: () => void;
  onDeleteLesson: (id: string, title: string) => void;
  onReorder: (ids: string[]) => void;
  onTransfer: (id: string, target: string) => void;
};

/** Coordinates native dragging while button/menu alternatives use the same save operations. */
export default function CourseModuleCard({
  module,
  modules,
  number,
  courseId,
  pending,
  first,
  last,
  drag,
  onStartDrag,
  onEndDrag,
  onDropModule,
  onDropItem,
  onMoveModule,
  onRename,
  onDeleteModule,
  onDeleteLesson,
  onReorder,
  onTransfer,
  onDeleteAssessment,
  onTransferAssessment,
}: Props) {
  const [renaming, setRenaming] = useState(false);
  const [over, setOver] = useState<string | null>(null);
  const acceptsItem =
    !pending &&
    drag?.kind === "item" &&
    (drag.moduleId === module.id || !!drag.lessonId || !!drag.assessmentId);
  const destinations = modules.filter((other) => other.id !== module.id);
  /** Reorders a stable SQL row rather than recreating a lesson. */
  function move(index: number, direction: -1 | 1) {
    const target = index + direction;
    if (target < 0 || target >= module.items.length) return;
    const ids = module.items.map((item) => item.id);
    const [id] = ids.splice(index, 1);
    ids.splice(target, 0, id);
    onReorder(ids);
  }
  /** A header drop moves a module or appends an accepted lesson to its destination. */
  function drop(event: DragEvent<HTMLElement>) {
    if (pending || !drag) return;
    event.preventDefault();
    event.stopPropagation();
    if (drag.kind === "module") onDropModule();
    else if (acceptsItem) onDropItem(module.items.length);
    setOver(null);
  }
  return (
    <section
      className={`learning-module ${over === "module" && drag ? "is-module-target" : ""} ${drag?.kind === "module" && drag.moduleId === module.id ? "is-dragging-module" : ""}`}
      aria-label={`Module ${module.name}`}
      data-module-id={module.id}
      onDragOver={(event) => {
        if (!pending && (drag?.kind === "module" || acceptsItem)) {
          event.preventDefault();
          event.dataTransfer.dropEffect = "move";
          setOver("module");
        }
      }}
      onDragLeave={(event) => {
        if (!event.currentTarget.contains(event.relatedTarget as Node | null))
          setOver(null);
      }}
      onDrop={drop}
    >
      <header className="learning-module__header">
        <div className="learning-module__identity">
          <button
            type="button"
            className="learning-drag-handle learning-module__grip"
            draggable={!pending}
            disabled={pending}
            aria-label={`Drag module ${module.name} to reorder`}
            onDragStart={(event) => {
              event.stopPropagation();
              onStartDrag(event, { kind: "module", moduleId: module.id });
            }}
            onDragEnd={() => {
              setOver(null);
              onEndDrag();
            }}
          >
            <LuGripVertical aria-hidden="true" />
          </button>
          <div className="learning-module__name">
            <p className="learning-module__number">
              Module {String(number).padStart(2, "0")}
            </p>
            {renaming ? (
              <ModuleNameForm
                initialName={module.name}
                label="Module name"
                submitLabel="Save name"
                onSubmit={async (name) => {
                  await onRename(name);
                  setRenaming(false);
                }}
                onCancel={() => setRenaming(false)}
              />
            ) : (
              <h2>{module.name}</h2>
            )}
          </div>
        </div>
        {!renaming && (
          <div className="learning-module__actions">
            <div className="learning-module__order">
              <button
                type="button"
                className="learning-order-button"
                disabled={pending || first}
                aria-label={`Move module ${module.name} up`}
                onClick={() => onMoveModule(-1)}
              >
                <LuArrowUp />
              </button>
              <button
                type="button"
                className="learning-order-button"
                disabled={pending || last}
                aria-label={`Move module ${module.name} down`}
                onClick={() => onMoveModule(1)}
              >
                <LuArrowDown />
              </button>
            </div>
            <div className="learning-module__action-buttons">
              <Link
                className="learning-button learning-button--create learning-button--small learning-button--module-action"
                to={lessonEditorPath(courseId, module.id)}
                aria-disabled={pending}
                onClick={(event) => {
                  if (pending) event.preventDefault();
                }}
              >
                <LuPlus aria-hidden="true" />
                Add lesson
              </Link>
              <Link
                className="learning-button learning-button--create learning-button--small learning-button--module-action"
                to={assessmentEditorPath(courseId, module.id)}
                aria-disabled={pending}
                onClick={(event) => {
                  if (pending) event.preventDefault();
                }}
              >
                <LuPlus aria-hidden="true" />
                Add assessment
              </Link>
              <button
                type="button"
                className="learning-button learning-button--secondary learning-button--small learning-button--module-action"
                disabled={pending}
                onClick={() => setRenaming(true)}
              >
                <LuPencil aria-hidden="true" />
                Rename
              </button>
              <button
                type="button"
                className="learning-button learning-button--danger learning-button--small learning-button--module-action"
                disabled={pending || module.items.length > 0}
                title={
                  module.items.length
                    ? "Remove all content before deleting this module"
                    : "Delete empty module"
                }
                onClick={onDeleteModule}
              >
                <LuTrash2 aria-hidden="true" />
                Delete module
              </button>
            </div>
          </div>
        )}
      </header>
      {module.items.length ? (
        <ol className="learning-module__items">
          {module.items.map((item, index) => {
            const href =
              item.kind === "lesson" && item.lessonId
                ? lessonEditorPath(courseId, module.id, item.lessonId)
                : item.assessmentId !== null
                  ? assessmentEditorPath(courseId, module.id, item.assessmentId)
                  : undefined;
            return (
              <li
                key={item.id}
                data-item-id={item.id}
                className={over === item.id && drag ? "is-drop-target" : ""}
                onDragOver={(event) => {
                  if (acceptsItem) {
                    event.preventDefault();
                    event.stopPropagation();
                    event.dataTransfer.dropEffect = "move";
                    setOver(item.id);
                  }
                }}
                onDrop={(event) => {
                  if (acceptsItem) {
                    event.preventDefault();
                    event.stopPropagation();
                    onDropItem(index);
                    setOver(null);
                  }
                }}
              >
                <ModuleContentRow
                  title={item.title}
                  kind={item.kind}
                  href={href}
                  editHref={href}
                  status={item.status}
                  canManage
                  disabled={pending}
                  first={index === 0}
                  last={index === module.items.length - 1}
                  destinations={destinations}
                  onMove={(direction) => move(index, direction)}
                  onTransfer={(target) => {
                    if (item.lessonId)
                      onTransfer(item.lessonId, String(target));
                    else if (item.assessmentId !== null)
                      onTransferAssessment(item.assessmentId, String(target));
                  }}
                  onDelete={
                    item.lessonId
                      ? () => onDeleteLesson(item.lessonId!, item.title)
                      : item.assessmentId !== null
                        ? () =>
                            onDeleteAssessment(item.assessmentId!, item.title)
                        : undefined
                  }
                  onDragStart={(event) => {
                    event.stopPropagation();
                    onStartDrag(event, {
                      kind: "item",
                      moduleId: module.id,
                      itemId: item.id,
                      ...(item.lessonId
                        ? { lessonId: item.lessonId }
                        : { assessmentId: item.assessmentId ?? undefined }),
                    });
                  }}
                  onDragEnd={() => {
                    setOver(null);
                    onEndDrag();
                  }}
                />
              </li>
            );
          })}
        </ol>
      ) : (
        <p className="learning-empty">
          <LuLayers aria-hidden="true" /> Add a lesson to this module.
        </p>
      )}
      {module.items.length > 0 && (
        <div
          className={`learning-module__drop-area ${acceptsItem && over === "module" ? "is-active" : ""}`}
          aria-label={`Drop a lesson at the end of ${module.name}`}
        />
      )}
    </section>
  );
}
