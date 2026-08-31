"use client";

import { useQuery } from "@tanstack/react-query";
import { apiFetch } from "@/lib/api";
import type { SlaQueueEntry, Ticket } from "@/lib/types";
import { PageHeader } from "@/components/PageHeader";
import { TicketTable } from "@/components/TicketTable";
import { EmptyState } from "@/components/EmptyState";
import { ErrorState } from "@/components/ErrorState";
import { SkeletonTable } from "@/components/Skeleton";
import { Shield } from "lucide-react";

/** The SLA queues return a flat projection; map it onto the shape TicketTable renders. */
function toTicket(entry: SlaQueueEntry, slaState: Ticket["slaState"]): Ticket {
  return {
    id: entry.id,
    ticketKey: entry.ticketKey,
    title: entry.title,
    status: entry.status,
    priority: entry.priority,
    assignedTo: entry.assignedEngineerId,
    assignedToName: entry.assignedEngineerName,
    teamName: entry.teamName,
    createdAt: entry.createdAt,
    // These queues sort by deadline, so that is the timestamp worth surfacing in the row.
    updatedAt: entry.resolutionDeadline ?? entry.createdAt,
    firstResponseDeadline: entry.firstResponseDeadline,
    resolutionDeadline: entry.resolutionDeadline,
    slaState,
  };
}

export default function SlaCommandCenterPage() {
  const atRiskQuery = useQuery({
    queryKey: ["sla", "at-risk"],
    queryFn: async () => {
      const entries = await apiFetch<SlaQueueEntry[]>("/sla/at-risk");
      return entries.map((entry) => toTicket(entry, "AT_RISK"));
    },
    // These queues drive an operational screen, so keep them reasonably fresh.
    refetchInterval: 60_000,
  });

  const breachedQuery = useQuery({
    queryKey: ["sla", "breached"],
    queryFn: async () => {
      const entries = await apiFetch<SlaQueueEntry[]>("/sla/breached");
      return entries.map((entry) => toTicket(entry, "BREACHED"));
    },
    refetchInterval: 60_000,
  });

  const isLoading = atRiskQuery.isLoading || breachedQuery.isLoading;
  const isError = atRiskQuery.isError || breachedQuery.isError;

  return (
    <div className="space-y-8">
      <PageHeader
        title="SLA command center"
        description="At-risk and breached tickets, soonest deadline first"
      />

      {isLoading && <SkeletonTable />}
      {isError && (
        <ErrorState
          message="Could not load SLA data."
          onRetry={() => {
            atRiskQuery.refetch();
            breachedQuery.refetch();
          }}
        />
      )}

      {!isLoading && !isError && (
        <>
          <section>
            <h2 className="mb-4 font-heading text-lg font-semibold text-amber">
              At risk ({atRiskQuery.data?.length ?? 0})
            </h2>
            {atRiskQuery.data?.length === 0 ? (
              <EmptyState
                icon={Shield}
                title="No at-risk tickets"
                description="Every open ticket is comfortably within its SLA target."
              />
            ) : (
              atRiskQuery.data && <TicketTable tickets={atRiskQuery.data} showAssignee />
            )}
          </section>

          <section>
            <h2 className="mb-4 font-heading text-lg font-semibold text-danger">
              Breached ({breachedQuery.data?.length ?? 0})
            </h2>
            {breachedQuery.data?.length === 0 ? (
              <EmptyState
                icon={Shield}
                title="No breached tickets"
                description="No SLA breaches on open tickets."
              />
            ) : (
              breachedQuery.data && (
                <TicketTable tickets={breachedQuery.data} showAssignee />
              )
            )}
          </section>
        </>
      )}
    </div>
  );
}
