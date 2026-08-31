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
import Link from "next/link";
import { Button } from "@/components/ui/Button";
import { Ticket as TicketIcon } from "lucide-react";

export default function MyTicketsPage() {
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["tickets", "my"],
    queryFn: async () => {
      const page = await apiFetch<Page<Ticket>>(
        `/tickets${buildQuery({ size: 50, sort: "updatedAt,desc" })}`
      );
      return normalizeTicketPage(page);
    },
  });

  return (
    <div>
      <PageHeader
        title="My tickets"
        description="All your support requests"
        actions={
          <Link href="/portal/tickets/new">
            <Button>New ticket</Button>
          </Link>
        }
      />

      {isLoading && <SkeletonTable />}
      {isError && (
        <ErrorState message="Could not load tickets." onRetry={() => refetch()} />
      )}
      {!isLoading && !isError && data?.content.length === 0 && (
        <EmptyState
          icon={TicketIcon}
          title="No tickets"
          description="You haven't submitted any support requests."
          actionLabel="Create ticket"
          actionHref="/portal/tickets/new"
        />
      )}
      {!isLoading && !isError && data && data.content.length > 0 && (
        <TicketTable tickets={data.content} />
      )}
    </div>
  );
}
