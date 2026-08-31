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

export default function PortalDashboardPage() {
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["tickets", "portal-dashboard"],
    queryFn: async () => {
      const page = await apiFetch<Page<Ticket>>(
        `/tickets${buildQuery({ size: 5, sort: "updatedAt,desc" })}`
      );
      return normalizeTicketPage(page);
    },
  });

  return (
    <div>
      <PageHeader
        title="Dashboard"
        description="Overview of your support requests"
        actions={
          <Link href="/portal/tickets/new">
            <Button>New ticket</Button>
          </Link>
        }
      />

      <section className="rounded-lg border border-border bg-surface p-6">
        <h2 className="font-heading text-lg font-semibold text-ink mb-4">
          Recent tickets
        </h2>
        {isLoading && <SkeletonTable rows={3} />}
        {isError && (
          <ErrorState message="Could not load tickets." onRetry={() => refetch()} />
        )}
        {!isLoading && !isError && data?.content.length === 0 && (
          <EmptyState
            icon={TicketIcon}
            title="No tickets yet"
            description="Create your first support request to get help from our team."
            actionLabel="Create ticket"
            actionHref="/portal/tickets/new"
          />
        )}
        {!isLoading && !isError && data && data.content.length > 0 && (
          <>
            <TicketTable tickets={data.content} />
            <div className="mt-4 text-right">
              <Link
                href="/portal/tickets"
                className="text-sm text-primary hover:underline"
              >
                View all tickets →
              </Link>
            </div>
          </>
        )}
      </section>
    </div>
  );
}
