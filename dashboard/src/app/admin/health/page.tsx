"use client";

import { useQuery } from "@tanstack/react-query";
import { apiFetch } from "@/lib/api";
import type { HealthSummary } from "@/lib/types";
import { PageHeader } from "@/components/PageHeader";
import { ErrorState } from "@/components/ErrorState";
import { SkeletonCard } from "@/components/Skeleton";
import { HeartPulse } from "lucide-react";

export default function AdminHealthPage() {
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["admin", "health"],
    queryFn: () => apiFetch<HealthSummary>("/admin/health"),
    refetchInterval: 30_000,
  });

  return (
    <div>
      <PageHeader title="System health" description="Service health summary" />

      {isLoading && <SkeletonCard />}
      {isError && (
        <ErrorState message="Could not load health status." onRetry={() => refetch()} />
      )}
      {data && (
        <div className="rounded-lg border border-border bg-surface p-6">
          <div className="flex items-center gap-3 mb-6">
            <HeartPulse
              className={`h-8 w-8 ${
                data.status === "UP" ? "text-teal" : "text-danger"
              }`}
              aria-hidden="true"
            />
            <div>
              <p className="font-heading text-lg font-semibold text-ink">
                Overall: {data.status}
              </p>
            </div>
          </div>

          {data.components && (
            <dl className="space-y-3">
              {Object.entries(data.components).map(([name, comp]) => (
                <div
                  key={name}
                  className="flex items-center justify-between rounded-md bg-surface-subtle px-4 py-3"
                >
                  <dt className="text-sm font-medium text-ink">{name}</dt>
                  <dd
                    className={`text-sm font-mono ${
                      comp.status === "UP" ? "text-teal" : "text-danger"
                    }`}
                  >
                    {comp.status}
                  </dd>
                </div>
              ))}
            </dl>
          )}
        </div>
      )}
    </div>
  );
}
