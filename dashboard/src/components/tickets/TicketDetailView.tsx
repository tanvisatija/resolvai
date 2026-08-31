"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { apiFetch } from "@/lib/api";
import type {
  AssignmentHistory,
  SlaStatus,
  Ticket,
  TicketMessage,
} from "@/lib/types";
import {
  normalizeMessage,
  normalizeTicketDetail,
  toBackendMessageBody,
  type BackendMessageDto,
  type BackendTicketDetail,
} from "@/lib/tickets";
import { PageHeader } from "@/components/PageHeader";
import { StatusBadge } from "@/components/badges/StatusBadge";
import { PriorityBadge } from "@/components/badges/PriorityBadge";
import { SlaTimer } from "@/components/SlaTimer";
import { SkeletonCard } from "@/components/Skeleton";
import { ErrorState } from "@/components/ErrorState";
import { Button } from "@/components/ui/Button";
import { formatRelativeTime, labelize } from "@/lib/utils";
import { useAuth } from "@/lib/auth";
import { useState } from "react";
import { motion } from "framer-motion";
import { Lock, MessageSquare, Send } from "lucide-react";
import { AttachmentPanel } from "@/components/tickets/AttachmentPanel";
import { TriagePanel } from "@/components/tickets/TriagePanel";

interface TicketDetailProps {
  ticketId: string;
  mode: "customer" | "engineer" | "manager";
}

function normalizeSla(raw: Record<string, unknown> | SlaStatus): SlaStatus {
  const r = raw as Record<string, unknown>;
  return {
    ticketId: String(r.ticketId ?? ""),
    firstResponseState: (r.firstResponseState ??
      r.firstResponseStatus ??
      "ON_TRACK") as SlaStatus["firstResponseState"],
    resolutionState: (r.resolutionState ??
      r.resolutionStatus ??
      "ON_TRACK") as SlaStatus["resolutionState"],
    firstResponseDeadline: (r.firstResponseDeadline as string) ?? undefined,
    resolutionDeadline: (r.resolutionDeadline as string) ?? undefined,
    firstResponseRemainingMs: r.firstResponseRemainingMs as number | undefined,
    resolutionRemainingMs: r.resolutionRemainingMs as number | undefined,
    pausedAt: (r.pausedAt as string) ?? undefined,
    pausedMillis: r.pausedMillis as number | undefined,
    escalatedAt: (r.escalatedAt as string) ?? undefined,
    escalationLevel: r.escalationLevel as number | undefined,
    policyName: (r.policyName as string) ?? undefined,
    businessHoursOnly: Boolean(r.businessHoursOnly),
    calendarName: (r.calendarName as string) ?? undefined,
    events: (r.events as SlaStatus["events"]) ?? [],
  };
}

/** Renders a paused SLA clock as "2h 15m", so an agent can see how long a wait has run. */
function formatPausedFor(pausedAt: string): string {
  const elapsedMs = Date.now() - new Date(pausedAt).getTime();
  if (!Number.isFinite(elapsedMs) || elapsedMs < 0) return "just now";
  const minutes = Math.floor(elapsedMs / 60_000);
  if (minutes < 60) return `${minutes}m`;
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours}h ${minutes % 60}m`;
  return `${Math.floor(hours / 24)}d ${hours % 24}h`;
}

export function TicketDetailView({ ticketId, mode }: TicketDetailProps) {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const [replyBody, setReplyBody] = useState("");
  const [messageType, setMessageType] = useState<"PUBLIC_REPLY" | "INTERNAL_NOTE">(
    "PUBLIC_REPLY"
  );
  const [confirmInternal, setConfirmInternal] = useState(false);
  const [showAiPanel, setShowAiPanel] = useState(false);

  const isStaff = mode === "engineer" || mode === "manager";

  const ticketQuery = useQuery({
    queryKey: ["ticket", ticketId],
    queryFn: async () => {
      const raw = await apiFetch<BackendTicketDetail | Ticket>(`/tickets/${ticketId}`);
      return normalizeTicketDetail(raw);
    },
  });

  const messagesQuery = useQuery({
    queryKey: ["ticket-messages", ticketId],
    queryFn: async () => {
      const raw = await apiFetch<BackendMessageDto[] | TicketMessage[]>(
        `/tickets/${ticketId}/messages`
      );
      return raw.map(normalizeMessage);
    },
  });

  const slaQuery = useQuery({
    queryKey: ["ticket-sla", ticketId],
    queryFn: async () => {
      const raw = await apiFetch<Record<string, unknown>>(`/tickets/${ticketId}/sla`);
      return normalizeSla(raw);
    },
  });

  const assignmentsQuery = useQuery({
    queryKey: ["ticket-assignments", ticketId],
    queryFn: () =>
      apiFetch<AssignmentHistory[]>(`/tickets/${ticketId}/assignments`),
    enabled: isStaff,
    retry: false,
  });

  const suggestionsQuery = useQuery({
    queryKey: ["ticket-suggestions", ticketId],
    queryFn: () =>
      apiFetch<{ suggestions: { type: string; title: string; content: string }[] }>(
        `/tickets/${ticketId}/suggestions`
      ),
    enabled: isStaff && showAiPanel,
    retry: false,
  });

  const sendMessage = useMutation({
    mutationFn: (input: { type: "PUBLIC_REPLY" | "INTERNAL_NOTE"; body: string }) =>
      apiFetch(`/tickets/${ticketId}/messages`, {
        method: "POST",
        body: toBackendMessageBody(input),
      }),
    onSuccess: () => {
      setReplyBody("");
      setConfirmInternal(false);
      queryClient.invalidateQueries({ queryKey: ["ticket-messages", ticketId] });
    },
  });

  const transition = useMutation({
    mutationFn: (targetStatus: string) =>
      apiFetch(`/tickets/${ticketId}/transitions`, {
        method: "POST",
        body: { targetStatus },
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["ticket", ticketId] });
    },
  });

  const acceptAssignment = useMutation({
    mutationFn: () =>
      apiFetch(`/tickets/${ticketId}/assignments/accept`, { method: "POST" }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["ticket", ticketId] });
    },
  });

  if (ticketQuery.isLoading) return <SkeletonCard />;
  if (ticketQuery.isError || !ticketQuery.data) {
    return (
      <ErrorState
        message="Could not load ticket details."
        onRetry={() => ticketQuery.refetch()}
      />
    );
  }

  const ticket = ticketQuery.data;
  const messages = messagesQuery.data ?? [];
  const sla = slaQuery.data;
  const assignments = assignmentsQuery.data ?? [];

  const handleSend = () => {
    if (!replyBody.trim()) return;
    if (messageType === "INTERNAL_NOTE" && !confirmInternal) {
      setConfirmInternal(true);
      return;
    }
    sendMessage.mutate({ type: messageType, body: replyBody });
  };

  const staffTransitions = [
    "IN_PROGRESS",
    "WAITING_FOR_CUSTOMER",
    "RESOLVED",
    "ESCALATED",
  ].filter((s) => s !== ticket.status);

  return (
    <div className="space-y-6">
      <PageHeader
        title={
          <>
            <span className="font-mono text-primary mr-3">{ticket.ticketKey}</span>
            {ticket.title}
          </>
        }
        actions={
          <div className="flex items-center gap-2">
            <StatusBadge status={ticket.status} />
            <PriorityBadge priority={ticket.priority} />
          </div>
        }
      />

      <div className="grid grid-cols-1 lg:grid-cols-[1fr_var(--ticket-panel-width)] gap-6">
        {/* Main content */}
        <div className="space-y-6">
          {/* Description */}
          <section className="rounded-lg border border-border bg-surface p-6">
            <h2 className="font-heading text-lg font-semibold text-ink mb-3">
              Description
            </h2>
            <p className="text-sm text-ink whitespace-pre-wrap">
              {ticket.description ?? "No description provided."}
            </p>
            {ticket.classificationExplanation && isStaff && (
              <p className="mt-4 text-xs text-ink-muted border-t border-border pt-4">
                <strong>Classification:</strong> {ticket.classificationExplanation}
              </p>
            )}
          </section>

          <AttachmentPanel ticketId={ticketId} canManage={isStaff} />

          {/* Timeline */}
          <section className="rounded-lg border border-border bg-surface p-6">
            <h2 className="font-heading text-lg font-semibold text-ink mb-4">
              Timeline
            </h2>
            {messagesQuery.isLoading ? (
              <SkeletonCard />
            ) : messages.length === 0 ? (
              <p className="text-sm text-ink-muted">No messages yet.</p>
            ) : (
              <ol className="space-y-4" aria-label="Ticket timeline">
                {messages.map((msg) => (
                  <motion.li
                    key={msg.id}
                    initial={{ opacity: 0, y: 4 }}
                    animate={{ opacity: 1, y: 0 }}
                    transition={{ duration: 0.16 }}
                    className={
                      msg.type === "INTERNAL_NOTE"
                        ? "rounded-md border border-amber/30 bg-amber-subtle p-4"
                        : "rounded-md border border-border p-4"
                    }
                  >
                    <div className="flex items-center justify-between mb-2">
                      <div className="flex items-center gap-2">
                        {msg.type === "INTERNAL_NOTE" && (
                          <Lock className="h-3.5 w-3.5 text-amber" aria-hidden="true" />
                        )}
                        <span className="text-sm font-medium text-ink">
                          {msg.authorName ?? "System"}
                        </span>
                        <span className="text-xs text-ink-subtle">
                          {labelize(msg.type)}
                        </span>
                      </div>
                      <time
                        className="font-mono text-xs text-ink-subtle"
                        dateTime={msg.createdAt}
                      >
                        {formatRelativeTime(msg.createdAt)}
                      </time>
                    </div>
                    <p className="text-sm text-ink whitespace-pre-wrap">{msg.body}</p>
                  </motion.li>
                ))}
              </ol>
            )}
          </section>

          {/* Reply composer */}
          <section className="rounded-lg border border-border bg-surface p-6">
            <h2 className="font-heading text-lg font-semibold text-ink mb-4">
              {isStaff ? "Reply or note" : "Reply"}
            </h2>

            {isStaff && (
              <div className="flex gap-2 mb-4" role="tablist">
                <button
                  type="button"
                  role="tab"
                  aria-selected={messageType === "PUBLIC_REPLY"}
                  onClick={() => {
                    setMessageType("PUBLIC_REPLY");
                    setConfirmInternal(false);
                  }}
                  className={`flex items-center gap-1.5 rounded-md px-3 py-1.5 text-sm ${
                    messageType === "PUBLIC_REPLY"
                      ? "bg-primary-subtle text-primary"
                      : "text-ink-muted hover:bg-surface-subtle"
                  }`}
                >
                  <MessageSquare className="h-4 w-4" aria-hidden="true" />
                  Public reply
                </button>
                <button
                  type="button"
                  role="tab"
                  aria-selected={messageType === "INTERNAL_NOTE"}
                  onClick={() => setMessageType("INTERNAL_NOTE")}
                  className={`flex items-center gap-1.5 rounded-md px-3 py-1.5 text-sm ${
                    messageType === "INTERNAL_NOTE"
                      ? "bg-amber-subtle text-amber"
                      : "text-ink-muted hover:bg-surface-subtle"
                  }`}
                >
                  <Lock className="h-4 w-4" aria-hidden="true" />
                  Internal note
                </button>
              </div>
            )}

            {confirmInternal && (
              <div
                className="mb-4 rounded-md border border-amber bg-amber-subtle p-4"
                role="alert"
              >
                <p className="text-sm text-ink">
                  Internal notes are visible to staff only and will not be sent to
                  the customer. Continue?
                </p>
                <div className="mt-3 flex gap-2">
                  <Button
                    variant="secondary"
                    onClick={() => setConfirmInternal(false)}
                  >
                    Cancel
                  </Button>
                  <Button
                    onClick={() =>
                      sendMessage.mutate({
                        type: "INTERNAL_NOTE",
                        body: replyBody,
                      })
                    }
                    loading={sendMessage.isPending}
                  >
                    Confirm internal note
                  </Button>
                </div>
              </div>
            )}

            <textarea
              value={replyBody}
              onChange={(e) => setReplyBody(e.target.value)}
              rows={4}
              placeholder={
                messageType === "INTERNAL_NOTE"
                  ? "Write an internal note…"
                  : "Write your reply…"
              }
              className="w-full rounded-md border border-border bg-surface px-3 py-2 text-sm text-ink placeholder:text-ink-subtle focus-visible:outline-none focus-visible:ring-[var(--focus-ring)]"
              aria-label="Message body"
            />
            <div className="mt-3 flex justify-end">
              <Button
                onClick={handleSend}
                loading={sendMessage.isPending}
                disabled={!replyBody.trim() || confirmInternal}
              >
                <Send className="h-4 w-4" aria-hidden="true" />
                Send
              </Button>
            </div>
          </section>
        </div>

        {/* Side panel */}
        <aside className="space-y-4">
          {/* SLA */}
          {sla && (
            <section className="rounded-lg border border-border bg-surface p-4 space-y-4">
              <h2 className="font-heading text-sm font-semibold text-ink">
                SLA
              </h2>
              <SlaTimer
                label="First response"
                deadline={sla.firstResponseDeadline}
                remainingMs={sla.firstResponseRemainingMs}
                state={sla.firstResponseState}
              />
              <SlaTimer
                label="Resolution"
                deadline={sla.resolutionDeadline}
                remainingMs={sla.resolutionRemainingMs}
                state={sla.resolutionState}
              />
            </section>
          )}

          {/* SLA clock context */}
          {sla && (sla.pausedAt || sla.businessHoursOnly || sla.escalatedAt) && (
            <section className="rounded-lg border border-border bg-surface p-4 text-xs">
              <h2 className="mb-2 font-heading text-sm font-semibold text-ink">SLA clock</h2>
              {sla.pausedAt && (
                <p className="text-ink-muted">
                  Paused for{" "}
                  <span className="font-mono text-ink">{formatPausedFor(sla.pausedAt)}</span>{" "}
                  awaiting the customer. Deadlines extend by the same amount when they reply.
                </p>
              )}
              {sla.businessHoursOnly && (
                <p className="mt-2 text-ink-muted">
                  Measured against business hours
                  {sla.calendarName ? `: ${sla.calendarName}` : ""}.
                </p>
              )}
              {sla.escalatedAt && (
                <p className="mt-2 text-danger">
                  Escalated {formatRelativeTime(sla.escalatedAt)}
                  {sla.escalationLevel ? ` (level ${sla.escalationLevel})` : ""}.
                </p>
              )}
            </section>
          )}

          {isStaff && <TriagePanel ticket={ticket} />}

          {/* Assignment */}
          {isStaff && (
            <section className="rounded-lg border border-border bg-surface p-4">
              <h2 className="font-heading text-sm font-semibold text-ink mb-3">
                Assignment
              </h2>
              <p className="text-sm text-ink-muted">
                {ticket.assignedToName ?? "Unassigned"}
                {ticket.teamName && ` · ${ticket.teamName}`}
              </p>
              {!ticket.assignedTo && user?.role === "ENGINEER" && (
                <Button
                  variant="secondary"
                  className="mt-3 w-full"
                  onClick={() => acceptAssignment.mutate()}
                  loading={acceptAssignment.isPending}
                >
                  Accept ticket
                </Button>
              )}
              {assignments.length > 0 && (
                <ol className="mt-4 space-y-2 border-t border-border pt-4">
                  {assignments.map((a) => (
                    <li key={a.id} className="text-xs text-ink-muted">
                      <span className="font-mono">
                        {formatRelativeTime(a.createdAt)}
                      </span>
                      {" — "}
                      {a.assignedToName ?? a.teamName}
                      {a.reason && `: ${a.reason}`}
                    </li>
                  ))}
                </ol>
              )}
            </section>
          )}

          {/* Status transitions */}
          {isStaff && staffTransitions.length > 0 && (
            <section className="rounded-lg border border-border bg-surface p-4">
              <h2 className="font-heading text-sm font-semibold text-ink mb-3">
                Change status
              </h2>
              <div className="flex flex-wrap gap-2">
                {staffTransitions.map((status) => (
                  <Button
                    key={status}
                    variant="secondary"
                    className="text-xs"
                    onClick={() => transition.mutate(status)}
                    loading={transition.isPending}
                  >
                    {labelize(status)}
                  </Button>
                ))}
              </div>
            </section>
          )}

          {/* AI Panel */}
          {isStaff && (
            <section className="rounded-lg border border-border bg-surface p-4">
              <button
                type="button"
                onClick={() => setShowAiPanel(!showAiPanel)}
                className="font-heading text-sm font-semibold text-ink w-full text-left"
                aria-expanded={showAiPanel}
              >
                AI suggestions
              </button>
              {showAiPanel && (
                <div className="mt-3 space-y-3">
                  {suggestionsQuery.isLoading && (
                    <p className="text-xs text-ink-muted">Loading…</p>
                  )}
                  {suggestionsQuery.data?.suggestions?.map((s, i) => (
                    <div
                      key={i}
                      className="rounded-md bg-surface-subtle p-3 text-xs"
                    >
                      <p className="font-medium text-ink">{s.title}</p>
                      <p className="mt-1 text-ink-muted">{s.content}</p>
                    </div>
                  )) ?? (
                    !suggestionsQuery.isLoading && (
                      <p className="text-xs text-ink-muted">
                        No suggestions available.
                      </p>
                    )
                  )}
                </div>
              )}
            </section>
          )}

          {/* Meta */}
          <section className="rounded-lg border border-border bg-surface p-4 text-xs text-ink-muted space-y-2">
            <p>
              Created{" "}
              <time className="font-mono" dateTime={ticket.createdAt}>
                {formatRelativeTime(ticket.createdAt)}
              </time>
            </p>
            {ticket.category && <p>Category: {ticket.category}</p>}
            {ticket.product && <p>Product: {ticket.product}</p>}
            {ticket.tags && ticket.tags.length > 0 && (
              <p>Tags: {ticket.tags.join(", ")}</p>
            )}
          </section>
        </aside>
      </div>
    </div>
  );
}
