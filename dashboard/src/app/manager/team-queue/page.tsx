"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { apiFetch, buildQuery } from "@/lib/api";
import type { Page, Ticket } from "@/lib/types";
import { normalizeTicketPage } from "@/lib/tickets";
import { PageHeader } from "@/components/PageHeader";
import { TicketTable } from "@/components/TicketTable";
import { EmptyState } from "@/components/EmptyState";
import { ErrorState } from "@/components/ErrorState";
import { SkeletonTable } from "@/components/Skeleton";
import { Button } from "@/components/ui/Button";
import {
  EMPTY_FILTERS,
  TicketFilterBar,
  toTicketQuery,
  type TicketFilters,
} from "@/components/tickets/TicketFilterBar";
import { BulkActionBar } from "@/components/tickets/BulkActionBar";
import { Layers } from "lucide-react";
import { useState } from "react";

const PAGE_SIZE = 25;

export default function TeamQueuePage() {
  const [filters, setFilters] = useState<TicketFilters>({
    ...EMPTY_FILTERS,
    sort: "priority,desc",
  });
  const [page, setPage] = useState(0);
  const [selectedIds, setSelectedIds] = useState<string[]>([]);

  const query = toTicketQuery(filters, page, PAGE_SIZE);
  const queryKey = ["tickets", "team-queue", query] as const;

  const { data, isLoading, isError, refetch, isFetching } = useQuery({
    queryKey,
    queryFn: async () => {
      const result = await apiFetch<Page<Ticket>>(`/tickets${buildQuery(query)}`);
      return normalizeTicketPage(result);
    },
    // Keeps the previous page on screen while the next one loads, so paging does not flash.
    placeholderData: keepPreviousData,
  });

  function applyFilters(next: TicketFilters) {
    setFilters(next);
    setPage(0);
    setSelectedIds([]);
  }

  const tickets = data?.content ?? [];
  const totalPages = data?.totalPages ?? 0;

  return (
    <div>
      <PageHeader
        title="Team queue"
        description="All active tickets across teams — filter, then act on many at once"
      />

      <TicketFilterBar filters={filters} onChange={applyFilters} />

      <BulkActionBar
        selectedIds={selectedIds}
        onClear={() => setSelectedIds([])}
        invalidateKey={["tickets"]}
      />

      {isLoading && <SkeletonTable />}
      {isError && (
        <ErrorState message="Could not load team queue." onRetry={() => refetch()} />
      )}
      {!isLoading && !isError && tickets.length === 0 && (
        <EmptyState
          icon={Layers}
          title="No matching tickets"
          description="Nothing in the queue matches the current filters."
        />
      )}
      {!isLoading && !isError && tickets.length > 0 && (
        <>
          <TicketTable
            tickets={tickets}
            showAssignee
            selectable
            selectedIds={selectedIds}
            onSelectionChange={setSelectedIds}
          />

          <div className="mt-4 flex items-center justify-between">
            <p className="text-sm text-ink-muted" aria-live="polite">
              {data?.totalElements ?? 0} ticket{data?.totalElements === 1 ? "" : "s"}
              {isFetching ? " · updating…" : ""}
            </p>
            <div className="flex items-center gap-2">
              <Button
                variant="secondary"
                onClick={() => setPage((p) => Math.max(p - 1, 0))}
                disabled={page === 0}
              >
                Previous
              </Button>
              <span className="text-sm text-ink-muted">
                Page {page + 1} of {Math.max(totalPages, 1)}
              </span>
              <Button
                variant="secondary"
                onClick={() => setPage((p) => p + 1)}
                disabled={page + 1 >= totalPages}
              >
                Next
              </Button>
            </div>
          </div>
        </>
      )}
    </div>
  );
}
