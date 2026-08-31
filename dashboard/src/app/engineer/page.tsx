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
import { Inbox } from "lucide-react";
import { useAuth } from "@/lib/auth";

export default function EngineerWorkQueuePage() {
  const { user } = useAuth();

  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["tickets", "engineer-queue", user?.id],
    queryFn: async () => {
      const page = await apiFetch<Page<Ticket>>(
        `/tickets${buildQuery({
          assignedTo: user!.id,
          size: 50,
          sort: "updatedAt,desc",
        })}`
      );
      return normalizeTicketPage(page);
    },
    enabled: !!user?.id,
  });

  return (
    <div>
      <PageHeader
        title="Work queue"
        description="Tickets assigned to you"
      />

      {isLoading && <SkeletonTable />}
      {isError && (
        <ErrorState message="Could not load queue." onRetry={() => refetch()} />
      )}
      {!isLoading && !isError && data?.content.length === 0 && (
        <EmptyState
          icon={Inbox}
          title="Queue is empty"
          description="No tickets are currently assigned to you."
          actionLabel="Check unassigned"
          actionHref="/engineer/unassigned"
        />
      )}
      {!isLoading && !isError && data && data.content.length > 0 && (
        <TicketTable tickets={data.content} showAssignee />
      )}
    </div>
  );
}
