"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ApiRequestError, apiFetch } from "@/lib/api";
import type { BulkResult, Team } from "@/lib/types";
import { Button } from "@/components/ui/Button";
import { useState } from "react";
import { CheckCircle2, Users, X } from "lucide-react";

interface EngineerOption {
  id: string;
  email: string;
  firstName?: string;
  lastName?: string;
}

interface BulkActionBarProps {
  selectedIds: string[];
  onClear: () => void;
  /** Invalidated after a successful bulk run so the queue reflects the change. */
  invalidateKey: readonly unknown[];
}

const selectClass =
  "rounded-md border border-border bg-surface px-2.5 py-1.5 text-sm text-ink focus-visible:outline-none focus-visible:ring-[var(--focus-ring)]";

export function BulkActionBar({ selectedIds, onClear, invalidateKey }: BulkActionBarProps) {
  const queryClient = useQueryClient();
  const [operation, setOperation] = useState("ASSIGN");
  const [engineerId, setEngineerId] = useState("");
  const [teamId, setTeamId] = useState("");
  const [priority, setPriority] = useState("HIGH");
  const [targetStatus, setTargetStatus] = useState("IN_PROGRESS");
  const [result, setResult] = useState<BulkResult | null>(null);
  const [error, setError] = useState<string | null>(null);

  const engineersQuery = useQuery({
    queryKey: ["users", "engineers"],
    queryFn: () =>
      apiFetch<{ content: EngineerOption[] }>("/users?role=SUPPORT_ENGINEER&size=100"),
    enabled: operation === "ASSIGN",
    retry: false,
  });

  const teamsQuery = useQuery({
    queryKey: ["teams"],
    queryFn: () => apiFetch<Team[]>("/teams"),
    enabled: operation === "TEAM",
    retry: false,
  });

  const runBulk = useMutation({
    mutationFn: () =>
      apiFetch<BulkResult>("/tickets/bulk", {
        method: "POST",
        body: {
          operation,
          ticketIds: selectedIds,
          engineerId: operation === "ASSIGN" ? engineerId || null : null,
          teamId: operation === "TEAM" ? teamId || null : null,
          targetStatus: operation === "TRANSITION" ? targetStatus : null,
          priority: operation === "PRIORITY" ? priority : null,
        },
      }),
    onSuccess: (data) => {
      setError(null);
      setResult(data);
      queryClient.invalidateQueries({ queryKey: invalidateKey });
      if (data.failed === 0) {
        onClear();
      }
    },
    onError: (err) => {
      setResult(null);
      setError(err instanceof ApiRequestError ? err.message : "Bulk update failed.");
    },
  });

  const engineers = engineersQuery.data?.content ?? [];
  const teams = teamsQuery.data ?? [];

  const canRun =
    selectedIds.length > 0 &&
    !runBulk.isPending &&
    (operation !== "ASSIGN" || engineerId !== "") &&
    (operation !== "TEAM" || teamId !== "");

  if (selectedIds.length === 0) {
    return null;
  }

  return (
    <div
      role="region"
      aria-label="Bulk actions"
      className="mb-4 rounded-lg border border-primary/30 bg-primary-subtle p-3"
    >
      <div className="flex flex-wrap items-center gap-2">
        <span className="flex items-center gap-1.5 text-sm font-medium text-ink">
          <Users className="h-4 w-4" aria-hidden />
          {selectedIds.length} selected
        </span>

        <select
          value={operation}
          onChange={(event) => {
            setOperation(event.target.value);
            setResult(null);
          }}
          aria-label="Bulk operation"
          className={selectClass}
        >
          <option value="ASSIGN">Assign to engineer</option>
          <option value="TEAM">Move to team</option>
          <option value="PRIORITY">Set priority</option>
          <option value="TRANSITION">Change status</option>
        </select>

        {operation === "ASSIGN" && (
          <select
            value={engineerId}
            onChange={(event) => setEngineerId(event.target.value)}
            aria-label="Engineer"
            className={selectClass}
          >
            <option value="">Choose engineer…</option>
            {engineers.map((engineer) => (
              <option key={engineer.id} value={engineer.id}>
                {engineer.firstName
                  ? `${engineer.firstName} ${engineer.lastName ?? ""}`.trim()
                  : engineer.email}
              </option>
            ))}
          </select>
        )}

        {operation === "TEAM" && (
          <select
            value={teamId}
            onChange={(event) => setTeamId(event.target.value)}
            aria-label="Team"
            className={selectClass}
          >
            <option value="">Choose team…</option>
            {teams.map((team) => (
              <option key={team.id} value={team.id}>
                {team.name}
              </option>
            ))}
          </select>
        )}

        {operation === "PRIORITY" && (
          <select
            value={priority}
            onChange={(event) => setPriority(event.target.value)}
            aria-label="Priority"
            className={selectClass}
          >
            <option value="URGENT">Urgent</option>
            <option value="HIGH">High</option>
            <option value="MEDIUM">Medium</option>
            <option value="LOW">Low</option>
          </select>
        )}

        {operation === "TRANSITION" && (
          <select
            value={targetStatus}
            onChange={(event) => setTargetStatus(event.target.value)}
            aria-label="Target status"
            className={selectClass}
          >
            <option value="IN_PROGRESS">In progress</option>
            <option value="WAITING_FOR_CUSTOMER">Waiting on customer</option>
            <option value="RESOLVED">Resolved</option>
            <option value="CLOSED">Closed</option>
            <option value="ESCALATED">Escalated</option>
          </select>
        )}

        <Button onClick={() => runBulk.mutate()} disabled={!canRun}>
          {runBulk.isPending ? "Applying…" : "Apply"}
        </Button>

        <button
          type="button"
          onClick={() => {
            setResult(null);
            setError(null);
            onClear();
          }}
          className="inline-flex items-center gap-1.5 rounded-md px-2.5 py-1.5 text-sm text-ink-muted hover:bg-surface hover:text-ink"
        >
          <X className="h-3.5 w-3.5" aria-hidden />
          Cancel
        </button>
      </div>

      {error && (
        <p role="alert" className="mt-2 text-xs text-danger">
          {error}
        </p>
      )}

      {result && (
        <div className="mt-2 text-xs" role="status">
          <p className="flex items-center gap-1.5 text-ink">
            <CheckCircle2 className="h-3.5 w-3.5 text-teal" aria-hidden />
            {result.succeeded} of {result.requested} updated
            {result.failed > 0 ? `, ${result.failed} failed` : ""}
          </p>
          {result.failed > 0 && (
            <ul className="mt-1 space-y-0.5 text-ink-muted">
              {result.outcomes
                .filter((outcome) => !outcome.success)
                .slice(0, 5)
                .map((outcome) => (
                  <li key={outcome.ticketId} className="font-mono">
                    {outcome.ticketId.slice(0, 8)}… — {outcome.error}
                  </li>
                ))}
            </ul>
          )}
        </div>
      )}
    </div>
  );
}
