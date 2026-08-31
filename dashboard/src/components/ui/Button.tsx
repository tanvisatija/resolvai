import { cn } from "@/lib/utils";
import { forwardRef, type ButtonHTMLAttributes } from "react";

type Variant = "primary" | "secondary" | "ghost" | "danger";

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: Variant;
  loading?: boolean;
}

const variants: Record<Variant, string> = {
  primary:
    "bg-primary text-ink-inverse hover:bg-primary-hover focus-visible:ring-[var(--focus-ring)]",
  secondary:
    "bg-surface text-ink border border-border hover:bg-surface-subtle focus-visible:ring-[var(--focus-ring)]",
  ghost:
    "bg-transparent text-ink-muted hover:bg-surface-subtle hover:text-ink focus-visible:ring-[var(--focus-ring)]",
  danger:
    "bg-danger text-ink-inverse hover:opacity-90 focus-visible:ring-[var(--focus-ring)]",
};

export const Button = forwardRef<HTMLButtonElement, ButtonProps>(
  ({ className, variant = "primary", loading, disabled, children, ...props }, ref) => (
    <button
      ref={ref}
      disabled={disabled || loading}
      className={cn(
        "inline-flex items-center justify-center gap-2 rounded-md px-4 py-2 text-sm font-medium transition-colors duration-normal focus-visible:outline-none disabled:opacity-50 disabled:cursor-not-allowed",
        variants[variant],
        className
      )}
      {...props}
    >
      {loading ? "Loading…" : children}
    </button>
  )
);
Button.displayName = "Button";
