/** @file Provides an accessible, styled confirmation with native focus trapping. */
import { useEffect, useId, useRef } from "react";
import { LuTriangleAlert, LuX } from "react-icons/lu";
import "../../styles/Modules/ConfirmationDialog.css";

type Props = {
  title: string;
  description: string;
  confirmLabel: string;
  pending: boolean;
  confirmTone?: "danger" | "create";
  pendingLabel?: string;
  error?: string;
  onCancel: () => void;
  onConfirm: () => void;
};
/** The browser dialog handles focus trapping and restores focus when it closes. */
export default function ConfirmationDialog({
  confirmTone = "danger",
  pendingLabel = "Deleting…",
  title,
  description,
  confirmLabel,
  pending,
  error,
  onCancel,
  onConfirm,
}: Props) {
  const dialog = useRef<HTMLDialogElement>(null);
  const cancel = useRef<HTMLButtonElement>(null);
  const titleId = useId();
  const descriptionId = useId();
  useEffect(() => {
    const element = dialog.current;
    if (!element) return;
    element.showModal();
    cancel.current?.focus();
    return () => element.close();
  }, []);
  return (
    <dialog
      className="learning-dialog"
      ref={dialog}
      aria-labelledby={titleId}
      aria-describedby={descriptionId}
      onCancel={(event) => {
        event.preventDefault();
        if (!pending) onCancel();
      }}
    >
      <div className="learning-dialog__top">
        <span className="learning-dialog__icon">
          <LuTriangleAlert aria-hidden="true" />
        </span>
        <button
          type="button"
          className="learning-order-button"
          aria-label="Close confirmation"
          disabled={pending}
          onClick={onCancel}
        >
          <LuX />
        </button>
      </div>
      <h2 id={titleId}>{title}</h2>
      <p id={descriptionId}>{description}</p>
      {error && (
        <p className="learning-error" role="alert">
          {error}
        </p>
      )}
      <div className="learning-dialog__actions">
        <button
          ref={cancel}
          type="button"
          className="learning-button learning-button--danger"
          disabled={pending}
          onClick={onCancel}
        >
          Cancel
        </button>
        <button
          type="button"
          className={`learning-button learning-button--${confirmTone}`}
          disabled={pending}
          onClick={onConfirm}
        >
          {pending ? pendingLabel : confirmLabel}
        </button>
      </div>
    </dialog>
  );
}
