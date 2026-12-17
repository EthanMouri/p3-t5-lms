/** @file Provides the small name-only form used for creating and renaming modules. */
import { useState } from "react";
import type { FormEvent } from "react";
type Props = {
  initialName?: string;
  label: string;
  submitLabel: string;
  onSubmit: (name: string) => Promise<void>;
  onCancel?: () => void;
};
/** Keeps a failed name edit visible and clears a successful new-module form. */
export default function ModuleNameForm({
  initialName = "",
  label,
  submitLabel,
  onSubmit,
  onCancel,
}: Props) {
  const [name, setName] = useState(initialName);
  const [error, setError] = useState("");
  const [pending, setPending] = useState(false);
  /** Validates and awaits saving so duplicate submissions cannot race. */
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!name.trim()) {
      setError("Enter a module name.");
      return;
    }
    setPending(true);
    setError("");
    try {
      await onSubmit(name.trim());
      if (!onCancel) setName("");
    } catch (failure) {
      setError(
        failure instanceof Error ? failure.message : "Could not save module.",
      );
    } finally {
      setPending(false);
    }
  }
  return (
    <form className="learning-name-form" onSubmit={submit}>
      <label>
        {label}
        <input
          value={name}
          onChange={(event) => setName(event.target.value)}
          disabled={pending}
        />
      </label>
      <button
        className={
          onCancel
            ? "learning-button"
            : "learning-button learning-button--create"
        }
        disabled={pending}
      >
        {pending ? "Saving…" : submitLabel}
      </button>
      {onCancel && (
        <button
          type="button"
          className="learning-button learning-button--danger"
          onClick={onCancel}
          disabled={pending}
        >
          Cancel
        </button>
      )}
      {error && (
        <p className="learning-error" role="alert">
          {error}
        </p>
      )}
    </form>
  );
}
