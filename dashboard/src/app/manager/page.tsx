"use client";

import { useQuery } from "@tanstack/react-query";
import { apiFetch } from "@/lib/api";
import type { AnalyticsOverview } from "@/lib/types";
import { analyticsDateQuery } from "@/lib/date-range";
import { PageHeader } from "@/components/PageHeader";
import { ErrorState } from "@/components/ErrorState";
import { SkeletonCard } from "@/components/Skeleton";
import Link from "next/link";

function MetricCard({
  label,
  value,
  href,
  alert,
}: {
  label: string;
  value: string | number;
  href?: string;
  alert?: boolean;
}) {
  const content = (
    <div
      className={`rounded-lg border p-6 ${
        alert ? "border-danger/30 bg-danger-subtle" : "border-border bg-surface"
      }`}
    >
      <p className="text-sm text-ink-muted">{label}</p>
      <p className="mt-2 font-heading text-2xl font-semibold text-ink">{value}</p>
    </div>
  );
  if (href) {
    return (
      <Link
        href={href}
        className="block hover:opacity-90 focus-visible:outline-none focus-visible:ring-[var(--focus-ring)] rounded-lg"
      >
        {content}
      </Link>
    );
  }
  return content;
}

export default function ManagerOperationsPage() {
  const range = analyticsDateQuery("30d");
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["analytics", "overview", range.from, range.to],
    queryFn: () =>
      apiFetch<AnalyticsOverview>(
        `/analytics/overview?from=${encodeURIComponent(range.from)}&to=${encodeURIComponent(range.to)}`
      ),
  });

  return (
    <div>
      <PageHeader
        title="Operations overview"
        description="Real-time support operations metrics"
      />

      {isLoading && (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {Array.from({ length: 6 }).map((_, i) => (
            <SkeletonCard key={i} />
          ))}
        </div>
      )}
      {isError && (
        <ErrorState
          message="Could not load overview."
          onRetry={() => refetch()}
        />
      )}
      {data && (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          <MetricCard label="Open tickets" value={data.openTickets} href="/manager/team-queue" />
          <MetricCard label="Resolved today" value={data.resolvedToday} />
          <MetricCard
            label="SLA compliance"
            value={`${(data.slaCompliancePercent ?? 0).toFixed(1)}%`}
            href="/manager/sla"
          />
          <MetricCard
            label="Avg first response"
            value={`${Math.round(data.avgFirstResponseMinutes ?? 0)}m`}
          />
          <MetricCard
            label="Avg resolution"
            value={`${Math.round(data.avgResolutionMinutes ?? 0)}m`}
          />
          <MetricCard
            label="At risk"
            value={data.atRiskCount ?? 0}
            href="/manager/sla"
            alert={(data.atRiskCount ?? 0) > 0}
          />
          <MetricCard
            label="Breached"
            value={data.breachedCount ?? 0}
            href="/manager/sla"
            alert={(data.breachedCount ?? 0) > 0}
          />
        </div>
      )}
    </div>
  );
}
