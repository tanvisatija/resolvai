import { cn, labelize } from "@/lib/utils";
import type { TicketStatus } from "@/lib/types";

const statusStyles: Record<TicketStatus, string> = {
  NEW: "bg-surface-subtle text-status-new",
  TRIAGED: "bg-primary-subtle text-status-triaged",
  ASSIGNED: "bg-primary-subtle text-status-assigned",
  IN_PROGRESS: "bg-primary-subtle text-status-in-progress",
  WAITING_FOR_CUSTOMER: "bg-amber-subtle text-status-waiting",
  WAITING_ON_CUSTOMER: "bg-amber-subtle text-status-waiting",
  WAITING_FOR_INTERNAL_TEAM: "bg-amber-subtle text-status-waiting",
  RESOLVED: "bg-teal-subtle text-status-resolved",
  CLOSED: "bg-surface-subtle text-status-closed",
  ESCALATED: "bg-amber-subtle text-status-escalated",
  DUPLICATE: "bg-surface-subtle text-status-duplicate",
};

interface StatusBadgeProps {
  status: TicketStatus;
  className?: string;
}

export function StatusBadge({ status, className }: StatusBadgeProps) {
  return (
    <span
      className={cn(
        "inline-flex items-center rounded-sm px-2 py-0.5 text-xs font-medium",
        statusStyles[status] ?? "bg-surface-subtle text-ink-muted",
        className
      )}
      aria-label={`Status: ${labelize(status)}`}
    >
      {labelize(status)}
    </span>
  );
}
