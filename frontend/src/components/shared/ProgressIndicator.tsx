/** Shared outline progress symbols; only lesson completion is manually toggleable. */
import { LuCircleCheck, LuCircleMinus, LuCircleX } from "react-icons/lu";
import "../../styles/Modules/ProgressIndicator.css";
type Props = {
  state: "not-started" | "complete" | "missed";
  label: string;
  onToggle?: () => void;
  disabled?: boolean;
};
export default function ProgressIndicator({
  state,
  label,
  onToggle,
  disabled = false,
}: Props) {
  const icon =
    state === "complete" ? (
      <LuCircleCheck aria-hidden="true" />
    ) : state === "missed" ? (
      <LuCircleX aria-hidden="true" />
    ) : (
      <LuCircleMinus aria-hidden="true" />
    );
  return onToggle ? (
    <button
      type="button"
      className={`learning-progress-button learning-progress--${state}`}
      title={label}
      aria-label={label}
      aria-pressed={state === "complete"}
      disabled={disabled}
      onClick={onToggle}
    >
      {icon}
    </button>
  ) : (
    <span
      className={`learning-progress-icon learning-progress--${state}`}
      role="img"
      aria-label={label}
      title={label}
    >
      {icon}
    </span>
  );
}
