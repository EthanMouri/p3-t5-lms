/** Adds a module where a teacher is already working: below the final module, without scrolling up. */
import { useState } from "react";
import { LuPlus } from "react-icons/lu";
import ModuleNameForm from "./ModuleNameForm";
export default function CreateModuleFooter({
  pending,
  onCreate,
}: {
  pending: boolean;
  onCreate: (name: string) => Promise<void>;
}) {
  const [open, setOpen] = useState(false);
  return (
    <section
      className="learning-create learning-create--footer"
      aria-label="Create module at bottom"
    >
      {open ? (
        <>
          <h2>Create a new module</h2>
          <ModuleNameForm
            label="Module name"
            submitLabel="Create module"
            onCancel={() => setOpen(false)}
            onSubmit={async (name) => {
              await onCreate(name);
              setOpen(false);
            }}
          />
        </>
      ) : (
        <button
          type="button"
          className="learning-button learning-button--create"
          disabled={pending}
          onClick={() => setOpen(true)}
        >
          <LuPlus aria-hidden="true" />
          Create new module
        </button>
      )}
    </section>
  );
}
