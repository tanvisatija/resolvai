import { cn, labelize } from "@/lib/utils";
import type { TicketPriority } from "@/lib/types";

const priorityStyles: Record<TicketPriority, string> = {
  LOW: "bg-surface-subtle text-priority-low",
  MEDIUM: "bg-primary-subtle text-priority-medium",
  HIGH: "bg-amber-subtle text-priority-high",
  URGENT: "bg-danger-subtle text-priority-urgent",
};

interface PriorityBadgeProps {
  priority: TicketPriority;
  className?: string;
}

export function PriorityBadge({ priority, className }: PriorityBadgeProps) {
  return (
    <span
      className={cn(
        "inline-flex items-center rounded-sm px-2 py-0.5 text-xs font-medium",
        priorityStyles[priority],
        className
      )}
      aria-label={`Priority: ${labelize(priority)}`}
    >
      {labelize(priority)}
    </span>
  );
}
