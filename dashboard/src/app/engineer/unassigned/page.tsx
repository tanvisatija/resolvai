"use client";

import { useQuery } from "@tanstack/react-query";
import { apiFetch, buildQuery } from "@/lib/api";
import type { Page, Ticket } from "@/lib/types";
import { normalizeTicketPage } from "@/lib/tickets";
import { PageHeader } from "@/components/PageHeader";
import { TicketTable } from "@/components/TicketTable";
import { EmptyState } from "@/components/EmptyState";
import { ErrorState } from "@/components/ErrorState";
import { SkeletonTable } from "@/components/Skeleton";
import { UserPlus } from "lucide-react";

export default function UnassignedQueuePage() {
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["tickets", "unassigned"],
    queryFn: async () => {
      const page = await apiFetch<Page<Ticket>>(
        `/tickets${buildQuery({
          status: "TRIAGED",
          size: 50,
          sort: "priority,desc",
        })}`
      );
      return normalizeTicketPage(page);
    },
  });

  const unassigned = data?.content.filter((t) => !t.assignedTo) ?? [];

  return (
    <div>
      <PageHeader
        title="Unassigned queue"
        description="Triaged tickets waiting for an engineer"
      />

      {isLoading && <SkeletonTable />}
      {isError && (
        <ErrorState
          message="Could not load unassigned tickets."
          onRetry={() => refetch()}
        />
      )}
      {!isLoading && !isError && unassigned.length === 0 && (
        <EmptyState
          icon={UserPlus}
          title="No unassigned tickets"
          description="All triaged tickets have been picked up."
        />
      )}
      {!isLoading && !isError && unassigned.length > 0 && (
        <TicketTable tickets={unassigned} showAssignee />
      )}
    </div>
  );
}
