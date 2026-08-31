"use client";

import { useQuery } from "@tanstack/react-query";
import { apiFetch } from "@/lib/api";
import { PageHeader } from "@/components/PageHeader";
import { ErrorState } from "@/components/ErrorState";
import { SkeletonTable } from "@/components/Skeleton";
import { EmptyState } from "@/components/EmptyState";
import { Users } from "lucide-react";

interface WorkloadEntry {
  userId: string;
  userName: string;
  openTickets: number;
  avgResolutionMinutes: number;
  slaCompliancePercent: number;
}

export default function WorkloadPage() {
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["analytics", "workload"],
    queryFn: () =>
      apiFetch<WorkloadEntry[]>("/analytics/engineers/workload"),
  });

  return (
    <div>
      <PageHeader
        title="Engineer workload"
        description="Open tickets and performance by engineer"
      />

      {isLoading && <SkeletonTable rows={6} />}
      {isError && (
        <ErrorState
          message="Could not load workload data."
          onRetry={() => refetch()}
        />
      )}
      {!isLoading && !isError && data?.length === 0 && (
        <EmptyState
          icon={Users}
          title="No workload data"
          description="No engineer workload metrics available."
        />
      )}
      {!isLoading && !isError && data && data.length > 0 && (
        <div className="overflow-x-auto rounded-lg border border-border bg-surface">
          <table className="w-full text-sm">
            <thead className="bg-surface-subtle border-b border-border">
              <tr>
                <th className="px-4 py-3 text-left font-medium text-ink-muted">
                  Engineer
                </th>
                <th className="px-4 py-3 text-left font-medium text-ink-muted">
                  Open tickets
                </th>
                <th className="px-4 py-3 text-left font-medium text-ink-muted">
                  Avg resolution
                </th>
                <th className="px-4 py-3 text-left font-medium text-ink-muted">
                  SLA compliance
                </th>
              </tr>
            </thead>
            <tbody>
              {data.map((row) => (
                <tr
                  key={row.userId}
                  className="border-b border-border last:border-0 hover:bg-surface-subtle"
                >
                  <td className="px-4 py-3 text-ink">{row.userName}</td>
                  <td className="px-4 py-3 font-mono">{row.openTickets}</td>
                  <td className="px-4 py-3 font-mono">
                    {Math.round(row.avgResolutionMinutes)}m
                  </td>
                  <td className="px-4 py-3 font-mono">
                    {row.slaCompliancePercent.toFixed(1)}%
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
