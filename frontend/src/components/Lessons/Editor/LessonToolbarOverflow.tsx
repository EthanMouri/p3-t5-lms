/** @file Fits toolbar groups on one line and moves extra tools into a dropdown. */
import { useEffect, useLayoutEffect, useRef, useState } from "react";
import type { ReactNode } from "react";
import { LuEllipsis } from "react-icons/lu";

type Props = { children: ReactNode[] };
/** Measures real group widths, including language menus, instead of assuming a screen size. */
export default function LessonToolbarOverflow({ children }: Props) {
  const root = useRef<HTMLDivElement>(null);
  const groups = useRef<(HTMLDivElement | null)[]>([]);
  const more = useRef<HTMLButtonElement>(null);
  const [count, setCount] = useState(children.length);
  const [open, setOpen] = useState(false);
  useLayoutEffect(() => {
    const element = root.current;
    if (!element) return;
    let frame = 0;
    /** Reserves the More button only when every tool cannot fit in the available row. */
    function measure() {
      const widths = groups.current.map(
        (group) => group?.getBoundingClientRect().width ?? 0,
      );
      const gap = 6;
      const available = element!.clientWidth;
      const total =
        widths.reduce((sum, width) => sum + width, 0) +
        Math.max(0, widths.length - 1) * gap;
      let fit = widths.length;
      if (total > available) {
        const limit = available - 44 - gap;
        let used = 0;
        fit = 0;
        for (const width of widths) {
          const next = used + (fit ? gap : 0) + width;
          if (next > limit) break;
          used = next;
          fit++;
        }
      }
      setCount(fit);
    }
    const observer = new ResizeObserver(() => {
      cancelAnimationFrame(frame);
      frame = requestAnimationFrame(measure);
    });
    observer.observe(element);
    groups.current.forEach((group) => {
      if (group) observer.observe(group);
    });
    frame = requestAnimationFrame(measure);
    return () => {
      cancelAnimationFrame(frame);
      observer.disconnect();
    };
  }, [children]);
  useEffect(() => {
    if (!open) return;
    /** Closes the dropdown on an outside click or Escape while leaving editor content alone. */
    function outside(event: PointerEvent) {
      if (!root.current?.contains(event.target as Node)) setOpen(false);
    }
    function escape(event: KeyboardEvent) {
      if (event.key === "Escape") {
        event.preventDefault();
        setOpen(false);
        more.current?.focus();
      }
    }
    document.addEventListener("pointerdown", outside);
    document.addEventListener("keydown", escape);
    return () => {
      document.removeEventListener("pointerdown", outside);
      document.removeEventListener("keydown", escape);
    };
  }, [open]);
  return (
    <div
      className="lesson-editor__toolbar"
      role="group"
      aria-label="Lesson formatting tools"
    >
      <div className="lesson-toolbar-row" ref={root}>
        {children.map((group, index) => (
          <div
            key={index}
            ref={(element) => {
              groups.current[index] = element;
            }}
            className={
              index < count
                ? "lesson-toolbar-group"
                : "lesson-toolbar-group lesson-toolbar-group--measuring"
            }
            inert={index >= count}
          >
            {group}
          </div>
        ))}
        {count < children.length && (
          <button
            ref={more}
            type="button"
            className="lesson-editor__tool lesson-toolbar-more"
            aria-label="More tools"
            aria-expanded={open}
            onMouseDown={(event) => event.preventDefault()}
            onClick={() => setOpen((value) => !value)}
            title="More tools"
          >
            <LuEllipsis aria-hidden="true" />
          </button>
        )}
        {open && count < children.length && (
          <div
            className="lesson-toolbar-menu"
            role="group"
            aria-label="More formatting options"
            onClick={(event) => {
              if (
                (event.target as HTMLElement).closest("button:not(:disabled)")
              )
                setOpen(false);
            }}
          >
            {children.slice(count).map((group, index) => (
              <div className="lesson-toolbar-menu__group" key={index}>
                {group}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
