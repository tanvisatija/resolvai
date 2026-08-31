"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { ApiRequestError, apiFetch } from "@/lib/api";
import type { Ticket, TicketPriority } from "@/lib/types";
import { Button } from "@/components/ui/Button";
import { useState } from "react";
import { SlidersHorizontal } from "lucide-react";

const PRIORITIES: TicketPriority[] = ["LOW", "MEDIUM", "HIGH", "URGENT"];

interface TriagePanelProps {
  ticket: Ticket;
}

/**
 * Lets an agent re-triage a ticket. Changing priority or category re-derives the SLA policy on the
 * server, so the deadlines shown alongside will move too.
 */
export function TriagePanel({ ticket }: TriagePanelProps) {
  const queryClient = useQueryClient();
  const [priority, setPriority] = useState<TicketPriority>(ticket.priority);
  const [category, setCategory] = useState(ticket.category ?? "");
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState(false);

  const save = useMutation({
    mutationFn: () =>
      apiFetch(`/tickets/${ticket.id}`, {
        method: "PATCH",
        body: {
          priority: priority !== ticket.priority ? priority : null,
          category: category !== (ticket.category ?? "") ? category : null,
        },
      }),
    onSuccess: () => {
      setError(null);
      setSaved(true);
      queryClient.invalidateQueries({ queryKey: ["ticket", ticket.id] });
      queryClient.invalidateQueries({ queryKey: ["ticket-sla", ticket.id] });
      queryClient.invalidateQueries({ queryKey: ["ticket-messages", ticket.id] });
    },
    onError: (err) => {
      setSaved(false);
      setError(err instanceof ApiRequestError ? err.message : "Could not update ticket.");
    },
  });

  const isDirty = priority !== ticket.priority || category !== (ticket.category ?? "");

  return (
    <section className="rounded-lg border border-border bg-surface p-4">
      <h2 className="mb-3 flex items-center gap-2 font-heading text-sm font-semibold text-ink">
        <SlidersHorizontal className="h-3.5 w-3.5 text-ink-muted" aria-hidden />
        Triage
      </h2>

      <label htmlFor="triage-priority" className="mb-1 block text-xs text-ink-muted">
        Priority
      </label>
      <select
        id="triage-priority"
        value={priority}
        onChange={(event) => {
          setPriority(event.target.value as TicketPriority);
          setSaved(false);
        }}
        className="mb-3 w-full rounded-md border border-border bg-surface px-3 py-2 text-sm text-ink focus-visible:outline-none focus-visible:ring-[var(--focus-ring)]"
      >
        {PRIORITIES.map((value) => (
          <option key={value} value={value}>
            {value.charAt(0) + value.slice(1).toLowerCase()}
          </option>
        ))}
      </select>

      <label htmlFor="triage-category" className="mb-1 block text-xs text-ink-muted">
        Category
      </label>
      <input
        id="triage-category"
        type="text"
        value={category}
        onChange={(event) => {
          setCategory(event.target.value);
          setSaved(false);
        }}
        placeholder="e.g. Billing"
        className="mb-3 w-full rounded-md border border-border bg-surface px-3 py-2 text-sm text-ink placeholder:text-ink-subtle focus-visible:outline-none focus-visible:ring-[var(--focus-ring)]"
      />

      <Button
        variant="secondary"
        className="w-full"
        onClick={() => save.mutate()}
        disabled={!isDirty || save.isPending}
      >
        {save.isPending ? "Saving…" : "Save triage"}
      </Button>

      {isDirty && (
        <p className="mt-2 text-xs text-ink-subtle">
          Saving re-derives the SLA policy and recalculates deadlines.
        </p>
      )}
      {saved && !isDirty && (
        <p role="status" className="mt-2 text-xs text-teal">
          Triage updated.
        </p>
      )}
      {error && (
        <p role="alert" className="mt-2 text-xs text-danger">
          {error}
        </p>
      )}
    </section>
  );
}
