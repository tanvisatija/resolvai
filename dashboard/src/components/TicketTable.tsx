"use client";

import Link from "next/link";
import type { Ticket } from "@/lib/types";
import { StatusBadge } from "./badges/StatusBadge";
import { PriorityBadge } from "./badges/PriorityBadge";
import { formatRelativeTime } from "@/lib/utils";
import { useAuth } from "@/lib/auth";
import { ticketDetailPath } from "@/lib/nav";
import { AlertTriangle, PauseCircle } from "lucide-react";

interface TicketTableProps {
  tickets: Ticket[];
  showAssignee?: boolean;
  /** Enables the checkbox column that feeds the bulk-action bar. */
  selectable?: boolean;
  selectedIds?: string[];
  onSelectionChange?: (ids: string[]) => void;
}

/** A short SLA flag next to the title, so a breached ticket is visible without opening it. */
function SlaFlag({ ticket }: { ticket: Ticket }) {
  if (ticket.slaState === "BREACHED") {
    return (
      <span className="inline-flex items-center gap-1 rounded-full bg-danger/10 px-1.5 py-0.5 text-xs text-danger">
        <AlertTriangle className="h-3 w-3" aria-hidden />
        Breached
      </span>
    );
  }
  if (ticket.slaState === "AT_RISK") {
    return (
      <span className="inline-flex items-center gap-1 rounded-full bg-amber-subtle px-1.5 py-0.5 text-xs text-amber">
        <AlertTriangle className="h-3 w-3" aria-hidden />
        At risk
      </span>
    );
  }
  if (ticket.slaState === "PAUSED") {
    return (
      <span className="inline-flex items-center gap-1 rounded-full bg-surface-subtle px-1.5 py-0.5 text-xs text-ink-muted">
        <PauseCircle className="h-3 w-3" aria-hidden />
        Paused
      </span>
    );
  }
  return null;
}

export function TicketTable({
  tickets,
  showAssignee = false,
  selectable = false,
  selectedIds = [],
  onSelectionChange,
}: TicketTableProps) {
  const { user } = useAuth();

  const selected = new Set(selectedIds);
  const allSelected = tickets.length > 0 && tickets.every((t) => selected.has(t.id));

  function toggleOne(id: string) {
    if (!onSelectionChange) return;
    const next = new Set(selected);
    if (next.has(id)) {
      next.delete(id);
    } else {
      next.add(id);
    }
    onSelectionChange([...next]);
  }

  function toggleAll() {
    if (!onSelectionChange) return;
    onSelectionChange(allSelected ? [] : tickets.map((t) => t.id));
  }

  const columnCount = 5 + (showAssignee ? 1 : 0) + (selectable ? 1 : 0);

  return (
    <>
      {/* Desktop table */}
      <div className="hidden md:block overflow-x-auto rounded-lg border border-border bg-surface">
        <table className="w-full text-sm">
          <thead className="sticky top-0 bg-surface-subtle border-b border-border">
            <tr>
              {selectable && (
                <th scope="col" className="w-10 px-4 py-3">
                  <input
                    type="checkbox"
                    checked={allSelected}
                    onChange={toggleAll}
                    aria-label="Select all tickets on this page"
                    className="h-4 w-4 rounded border-border"
                  />
                </th>
              )}
              <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">
                Key
              </th>
              <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">
                Title
              </th>
              <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">
                Status
              </th>
              <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">
                Priority
              </th>
              {showAssignee && (
                <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">
                  Assignee
                </th>
              )}
              <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">
                Updated
              </th>
            </tr>
          </thead>
          <tbody>
            {tickets.length === 0 && (
              <tr>
                <td colSpan={columnCount} className="px-4 py-8 text-center text-ink-muted">
                  No tickets match these filters.
                </td>
              </tr>
            )}
            {tickets.map((ticket) => (
              <tr
                key={ticket.id}
                className={`border-b border-border last:border-0 transition-colors ${
                  selected.has(ticket.id) ? "bg-primary-subtle" : "hover:bg-surface-subtle"
                }`}
              >
                {selectable && (
                  <td className="px-4 py-3">
                    <input
                      type="checkbox"
                      checked={selected.has(ticket.id)}
                      onChange={() => toggleOne(ticket.id)}
                      aria-label={`Select ${ticket.ticketKey}`}
                      className="h-4 w-4 rounded border-border"
                    />
                  </td>
                )}
                <td className="px-4 py-3">
                  <Link
                    href={user ? ticketDetailPath(user.role, ticket.id) : "#"}
                    className="font-mono text-sm font-medium text-primary hover:underline focus-visible:outline-none focus-visible:ring-[var(--focus-ring)] rounded-sm"
                  >
                    {ticket.ticketKey}
                  </Link>
                </td>
                <td className="px-4 py-3 max-w-xs text-ink">
                  <div className="flex items-center gap-2">
                    <span className="truncate">{ticket.title}</span>
                    <SlaFlag ticket={ticket} />
                  </div>
                </td>
                <td className="px-4 py-3">
                  <StatusBadge status={ticket.status} />
                </td>
                <td className="px-4 py-3">
                  <PriorityBadge priority={ticket.priority} />
                </td>
                {showAssignee && (
                  <td className="px-4 py-3 text-ink-muted">
                    {ticket.assignedToName ?? (ticket.assignedTo ? "Assigned" : "Unassigned")}
                  </td>
                )}
                <td className="px-4 py-3 font-mono text-xs text-ink-subtle">
                  {formatRelativeTime(ticket.updatedAt)}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {/* Mobile definition list */}
      <dl className="md:hidden space-y-4">
        {tickets.map((ticket) => (
          <div
            key={ticket.id}
            className="rounded-lg border border-border bg-surface p-4 space-y-2"
          >
            <div className="flex items-center justify-between">
              <Link
                href={user ? ticketDetailPath(user.role, ticket.id) : "#"}
                className="font-mono text-sm font-medium text-primary"
              >
                {ticket.ticketKey}
              </Link>
              <StatusBadge status={ticket.status} />
            </div>
            <dt className="sr-only">Title</dt>
            <dd className="text-sm text-ink">{ticket.title}</dd>
            <div className="flex flex-wrap items-center gap-2">
              <PriorityBadge priority={ticket.priority} />
              <SlaFlag ticket={ticket} />
              <span className="font-mono text-xs text-ink-subtle">
                {formatRelativeTime(ticket.updatedAt)}
              </span>
            </div>
          </div>
        ))}
      </dl>
    </>
  );
}
