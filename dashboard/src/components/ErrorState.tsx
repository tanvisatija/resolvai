import { cn } from "@/lib/utils";
import { AlertTriangle } from "lucide-react";
import { Button } from "./ui/Button";

interface ErrorStateProps {
  title?: string;
  message?: string;
  onRetry?: () => void;
  className?: string;
}

export function ErrorState({
  title = "Something went wrong",
  message = "We couldn't load this content. Please try again.",
  onRetry,
  className,
}: ErrorStateProps) {
  return (
    <div
      className={cn(
        "flex flex-col items-center justify-center rounded-lg border border-danger/20 bg-danger-subtle px-6 py-12 text-center",
        className
      )}
      role="alert"
    >
      <AlertTriangle className="h-10 w-10 text-danger mb-4" aria-hidden="true" />
      <h3 className="font-heading text-lg font-semibold text-ink">{title}</h3>
      <p className="mt-2 max-w-md text-sm text-ink-muted">{message}</p>
      {onRetry && (
        <Button variant="secondary" className="mt-6" onClick={onRetry}>
          Try again
        </Button>
      )}
    </div>
  );
}
