"use client";

import { useQuery } from "@tanstack/react-query";
import { apiFetch } from "@/lib/api";
import type { RoutingRule } from "@/lib/types";
import { PageHeader } from "@/components/PageHeader";
import { ErrorState } from "@/components/ErrorState";
import { SkeletonTable } from "@/components/Skeleton";
import { EmptyState } from "@/components/EmptyState";
import { Route } from "lucide-react";

export default function AdminRoutingPage() {
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["admin", "routing-rules"],
    queryFn: () => apiFetch<RoutingRule[]>("/admin/routing-rules"),
  });

  return (
    <div>
      <PageHeader title="Routing rules" description="Automatic ticket routing configuration" />

      {isLoading && <SkeletonTable rows={4} />}
      {isError && (
        <ErrorState message="Could not load routing rules." onRetry={() => refetch()} />
      )}
      {!isLoading && !isError && data?.length === 0 && (
        <EmptyState icon={Route} title="No rules" description="No routing rules configured." />
      )}
      {!isLoading && !isError && data && data.length > 0 && (
        <ul className="space-y-3">
          {data.map((rule) => (
            <li
              key={rule.id}
              className="rounded-lg border border-border bg-surface p-4"
            >
              <div className="flex items-center justify-between">
                <h2 className="font-heading text-base font-semibold text-ink">
                  {rule.name}
                </h2>
                <span className="text-xs text-ink-subtle">
                  Priority {rule.priority} · {rule.active ? "Active" : "Inactive"}
                </span>
              </div>
              <p className="mt-2 text-sm text-ink-muted font-mono">{rule.conditions}</p>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
