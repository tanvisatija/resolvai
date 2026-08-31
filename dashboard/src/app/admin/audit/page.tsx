"use client";

import { useQuery } from "@tanstack/react-query";
import { apiFetch, buildQuery } from "@/lib/api";
import type { AuditEntry, Page } from "@/lib/types";
import { PageHeader } from "@/components/PageHeader";
import { ErrorState } from "@/components/ErrorState";
import { SkeletonTable } from "@/components/Skeleton";
import { EmptyState } from "@/components/EmptyState";
import { FileSearch } from "lucide-react";
import { formatRelativeTime } from "@/lib/utils";

export default function AdminAuditPage() {
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["admin", "audit"],
    queryFn: () =>
      apiFetch<Page<AuditEntry>>(
        `/admin/audit${buildQuery({ size: 50, sort: "timestamp,desc" })}`
      ),
  });

  return (
    <div>
      <PageHeader title="Audit explorer" description="System activity log" />

      {isLoading && <SkeletonTable rows={8} />}
      {isError && (
        <ErrorState message="Could not load audit log." onRetry={() => refetch()} />
      )}
      {!isLoading && !isError && data?.content.length === 0 && (
        <EmptyState icon={FileSearch} title="No entries" description="No audit entries found." />
      )}
      {!isLoading && !isError && data && data.content.length > 0 && (
        <div className="overflow-x-auto rounded-lg border border-border bg-surface">
          <table className="w-full text-sm">
            <thead className="bg-surface-subtle border-b border-border">
              <tr>
                <th className="px-4 py-3 text-left font-medium text-ink-muted">Time</th>
                <th className="px-4 py-3 text-left font-medium text-ink-muted">Action</th>
                <th className="px-4 py-3 text-left font-medium text-ink-muted">Actor</th>
                <th className="px-4 py-3 text-left font-medium text-ink-muted">Resource</th>
              </tr>
            </thead>
            <tbody>
              {data.content.map((entry) => (
                <tr key={entry.id} className="border-b border-border last:border-0 hover:bg-surface-subtle">
                  <td className="px-4 py-3 font-mono text-xs text-ink-subtle">
                    {formatRelativeTime(entry.timestamp)}
                  </td>
                  <td className="px-4 py-3 text-ink">{entry.action}</td>
                  <td className="px-4 py-3 text-ink-muted">{entry.actorEmail ?? "—"}</td>
                  <td className="px-4 py-3 text-ink-muted">
                    {entry.resourceType}
                    {entry.resourceId && ` / ${entry.resourceId.slice(0, 8)}…`}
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
