"use client";

import { useQuery } from "@tanstack/react-query";
import { apiFetch, apiFetchBlob, buildQuery, saveBlob } from "@/lib/api";
import { analyticsDateQuery } from "@/lib/date-range";
import { PageHeader } from "@/components/PageHeader";
import { ErrorState } from "@/components/ErrorState";
import { SkeletonCard } from "@/components/Skeleton";
import { Button } from "@/components/ui/Button";
import type {
  CategoryBreakdown,
  CsatSummary,
  EngineerPerformance,
  TrendPoint,
} from "@/lib/types";
import { useMemo, useState } from "react";
import { Download, Star } from "lucide-react";
import {
  Bar,
  BarChart,
  CartesianGrid,
  Legend,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";

interface CategoryPoint {
  category: string;
  count: number;
}

interface SlaCompliance {
  compliancePercent: number;
  total: number;
  compliant: number;
}

const RANGE_OPTIONS = [
  { value: "7d", label: "Last 7 days" },
  { value: "30d", label: "Last 30 days" },
  { value: "90d", label: "Last 90 days" },
];

const chartAxis = { fontSize: 12 };

function StatCard({
  label,
  value,
  hint,
}: {
  label: string;
  value: string;
  hint?: string;
}) {
  return (
    <div className="rounded-lg border border-border bg-surface p-4">
      <p className="text-sm text-ink-muted">{label}</p>
      <p className="mt-1 font-heading text-2xl font-semibold text-ink">{value}</p>
      {hint && <p className="mt-0.5 text-xs text-ink-subtle">{hint}</p>}
    </div>
  );
}

export default function AnalyticsPage() {
  const [rangeToken, setRangeToken] = useState("30d");
  const [exporting, setExporting] = useState(false);
  const [exportError, setExportError] = useState<string | null>(null);

  // Recomputed only when the token changes, so the query keys stay stable between renders.
  const range = useMemo(() => analyticsDateQuery(rangeToken), [rangeToken]);

  const trendQuery = useQuery({
    queryKey: ["analytics", "trend", range.from, range.to],
    queryFn: async () => {
      const points = await apiFetch<TrendPoint[]>(
        `/analytics/tickets/trend${buildQuery(range)}`
      );
      return points.map((point) => ({
        ...point,
        date: typeof point.date === "string" ? point.date.slice(5, 10) : point.date,
      }));
    },
  });

  const categoriesQuery = useQuery({
    queryKey: ["analytics", "categories", range.from, range.to],
    queryFn: () => apiFetch<CategoryPoint[]>(`/analytics/categories${buildQuery(range)}`),
  });

  const breakdownQuery = useQuery({
    queryKey: ["analytics", "category-breakdown", range.from, range.to],
    queryFn: () =>
      apiFetch<CategoryBreakdown[]>(`/analytics/categories/breakdown${buildQuery(range)}`),
    retry: false,
  });

  const complianceQuery = useQuery({
    queryKey: ["analytics", "compliance", range.from, range.to],
    queryFn: () => apiFetch<SlaCompliance>(`/analytics/sla/compliance${buildQuery(range)}`),
  });

  const csatQuery = useQuery({
    queryKey: ["analytics", "csat", range.from, range.to],
    queryFn: () => apiFetch<CsatSummary>(`/analytics/csat${buildQuery(range)}`),
    retry: false,
  });

  const performanceQuery = useQuery({
    queryKey: ["analytics", "performance", range.from, range.to],
    queryFn: () =>
      apiFetch<EngineerPerformance[]>(`/analytics/engineers/performance${buildQuery(range)}`),
    retry: false,
  });

  const isLoading =
    trendQuery.isLoading || categoriesQuery.isLoading || complianceQuery.isLoading;
  const isError = trendQuery.isError || categoriesQuery.isError || complianceQuery.isError;

  async function exportCsv() {
    setExporting(true);
    setExportError(null);
    try {
      const { blob, fileName } = await apiFetchBlob(
        `/analytics/export/tickets${buildQuery(range)}`
      );
      saveBlob(blob, fileName ?? `resolveai-tickets-${rangeToken}.csv`);
    } catch {
      setExportError("Export failed. Please try again.");
    } finally {
      setExporting(false);
    }
  }

  const csat = csatQuery.data;
  const performance = performanceQuery.data ?? [];

  return (
    <div className="space-y-8">
      <PageHeader
        title="Analytics"
        description="Volume, SLA performance, satisfaction, and per-engineer throughput"
      />

      <div className="flex flex-wrap items-center gap-2">
        <label htmlFor="analytics-range" className="text-sm text-ink-muted">
          Range
        </label>
        <select
          id="analytics-range"
          value={rangeToken}
          onChange={(event) => setRangeToken(event.target.value)}
          className="rounded-md border border-border bg-surface px-3 py-2 text-sm text-ink focus-visible:outline-none focus-visible:ring-[var(--focus-ring)]"
        >
          {RANGE_OPTIONS.map((option) => (
            <option key={option.value} value={option.value}>
              {option.label}
            </option>
          ))}
        </select>

        <Button variant="secondary" onClick={exportCsv} disabled={exporting} className="ml-auto">
          <Download className="mr-1.5 h-3.5 w-3.5" aria-hidden />
          {exporting ? "Preparing…" : "Export CSV"}
        </Button>
      </div>

      {exportError && (
        <p role="alert" className="text-sm text-danger">
          {exportError}
        </p>
      )}

      {isLoading && (
        <div className="grid gap-6 lg:grid-cols-2">
          <SkeletonCard />
          <SkeletonCard />
        </div>
      )}
      {isError && (
        <ErrorState
          message="Could not load analytics."
          onRetry={() => {
            trendQuery.refetch();
            categoriesQuery.refetch();
            complianceQuery.refetch();
          }}
        />
      )}

      {!isLoading && !isError && (
        <>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <StatCard
              label="SLA compliance"
              value={`${(complianceQuery.data?.compliancePercent ?? 0).toFixed(1)}%`}
              hint={`${complianceQuery.data?.compliant ?? 0} of ${
                complianceQuery.data?.total ?? 0
              } due tickets met target`}
            />
            <StatCard
              label="Average satisfaction"
              value={csat ? `${csat.averageRating.toFixed(2)} / 5` : "—"}
              hint={csat ? `${csat.ratedCount} ratings received` : undefined}
            />
            <StatCard
              label="Rating response rate"
              value={csat ? `${csat.responseRatePercent.toFixed(0)}%` : "—"}
              hint={csat ? `${csat.promoters} positive · ${csat.detractors} negative` : undefined}
            />
            <StatCard
              label="Engineers reporting"
              value={String(performance.length)}
              hint="Active support engineers in range"
            />
          </div>

          <section className="rounded-lg border border-border bg-surface p-6">
            <h2 className="mb-4 font-heading text-lg font-semibold text-ink">
              Created vs resolved
            </h2>
            <div className="h-64" aria-label="Created versus resolved tickets over time">
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={trendQuery.data ?? []}>
                  <CartesianGrid strokeDasharray="3 3" stroke="var(--border)" />
                  <XAxis dataKey="date" tick={chartAxis} />
                  <YAxis tick={chartAxis} allowDecimals={false} />
                  <Tooltip />
                  <Legend />
                  <Line
                    type="monotone"
                    dataKey="created"
                    name="Created"
                    stroke="var(--primary)"
                    strokeWidth={2}
                    dot={false}
                  />
                  <Line
                    type="monotone"
                    dataKey="resolved"
                    name="Resolved"
                    stroke="var(--teal)"
                    strokeWidth={2}
                    dot={false}
                  />
                  <Line
                    type="monotone"
                    dataKey="breached"
                    name="Breached"
                    stroke="var(--danger)"
                    strokeWidth={2}
                    dot={false}
                  />
                </LineChart>
              </ResponsiveContainer>
            </div>
          </section>

          <div className="grid gap-6 lg:grid-cols-2">
            <section className="rounded-lg border border-border bg-surface p-6">
              <h2 className="mb-4 font-heading text-lg font-semibold text-ink">
                Top categories
              </h2>
              <div className="h-64">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={categoriesQuery.data ?? []}>
                    <CartesianGrid strokeDasharray="3 3" stroke="var(--border)" />
                    <XAxis dataKey="category" tick={{ fontSize: 11 }} />
                    <YAxis tick={chartAxis} allowDecimals={false} />
                    <Tooltip />
                    <Bar dataKey="count" fill="var(--primary)" radius={[4, 4, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </section>

            <section className="rounded-lg border border-border bg-surface p-6">
              <h2 className="mb-4 font-heading text-lg font-semibold text-ink">
                Category health
              </h2>
              {breakdownQuery.data && breakdownQuery.data.length > 0 ? (
                <div className="max-h-64 overflow-y-auto">
                  <table className="w-full text-sm">
                    <caption className="sr-only">Per-category resolution and breach counts</caption>
                    <thead className="sticky top-0 bg-surface">
                      <tr className="border-b border-border">
                        <th scope="col" className="py-2 text-left font-medium text-ink-muted">Category</th>
                        <th scope="col" className="py-2 text-right font-medium text-ink-muted">Total</th>
                        <th scope="col" className="py-2 text-right font-medium text-ink-muted">Breached</th>
                        <th scope="col" className="py-2 text-right font-medium text-ink-muted">Avg hrs</th>
                      </tr>
                    </thead>
                    <tbody>
                      {breakdownQuery.data.map((row) => (
                        <tr key={row.category} className="border-b border-border last:border-0">
                          <td className="py-2 text-ink">{row.category}</td>
                          <td className="py-2 text-right font-mono text-xs">{row.total}</td>
                          <td
                            className={`py-2 text-right font-mono text-xs ${
                              row.breached > 0 ? "text-danger" : "text-ink-muted"
                            }`}
                          >
                            {row.breached}
                          </td>
                          <td className="py-2 text-right font-mono text-xs">
                            {row.avgResolutionHours.toFixed(1)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ) : (
                <p className="text-sm text-ink-muted">No category data in this range.</p>
              )}
            </section>
          </div>

          <section className="rounded-lg border border-border bg-surface p-6">
            <h2 className="mb-4 font-heading text-lg font-semibold text-ink">
              Engineer performance
            </h2>
            {performance.length === 0 ? (
              <p className="text-sm text-ink-muted">No engineer activity in this range.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-sm">
                  <caption className="sr-only">Per-engineer throughput and SLA performance</caption>
                  <thead>
                    <tr className="border-b border-border">
                      <th scope="col" className="py-2 text-left font-medium text-ink-muted">Engineer</th>
                      <th scope="col" className="py-2 text-right font-medium text-ink-muted">Assigned</th>
                      <th scope="col" className="py-2 text-right font-medium text-ink-muted">Resolved</th>
                      <th scope="col" className="py-2 text-right font-medium text-ink-muted">SLA</th>
                      <th scope="col" className="py-2 text-right font-medium text-ink-muted">Avg hrs</th>
                      <th scope="col" className="py-2 text-right font-medium text-ink-muted">CSAT</th>
                    </tr>
                  </thead>
                  <tbody>
                    {performance.map((engineer) => (
                      <tr key={engineer.engineerId} className="border-b border-border last:border-0">
                        <td className="py-2 text-ink">
                          {engineer.name}
                          <span className="block text-xs text-ink-subtle">{engineer.email}</span>
                        </td>
                        <td className="py-2 text-right font-mono text-xs">{engineer.assigned}</td>
                        <td className="py-2 text-right font-mono text-xs">{engineer.resolved}</td>
                        <td
                          className={`py-2 text-right font-mono text-xs ${
                            engineer.slaCompliancePercent < 90 ? "text-amber" : "text-ink"
                          }`}
                        >
                          {engineer.slaCompliancePercent.toFixed(0)}%
                        </td>
                        <td className="py-2 text-right font-mono text-xs">
                          {engineer.avgResolutionHours.toFixed(1)}
                        </td>
                        <td className="py-2 text-right font-mono text-xs">
                          {engineer.avgSatisfaction > 0 ? (
                            <span className="inline-flex items-center gap-1">
                              <Star className="h-3 w-3 text-amber" aria-hidden />
                              {engineer.avgSatisfaction.toFixed(1)}
                            </span>
                          ) : (
                            "—"
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}
