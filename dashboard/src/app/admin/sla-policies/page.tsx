"use client";

import { useQuery } from "@tanstack/react-query";
import { apiFetch } from "@/lib/api";
import type { BusinessCalendar, SlaPolicy, TicketPriority } from "@/lib/types";
import { PageHeader } from "@/components/PageHeader";
import { ErrorState } from "@/components/ErrorState";
import { SkeletonTable } from "@/components/Skeleton";
import { EmptyState } from "@/components/EmptyState";
import { CalendarClock, Clock, Shield } from "lucide-react";
import { PriorityBadge } from "@/components/badges/PriorityBadge";

const DAY_LABELS = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];

/** Renders minutes-from-midnight as a 24-hour clock time. */
function formatMinuteOfDay(minute: number): string {
  const hours = Math.floor(minute / 60);
  const minutes = minute % 60;
  return `${String(hours).padStart(2, "0")}:${String(minutes).padStart(2, "0")}`;
}

/** Turns "1,2,3,4,5" into "Mon-Fri", or a comma list when the days are not contiguous. */
function formatWorkDays(workDays: string): string {
  const days = workDays
    .split(",")
    .map((d) => Number.parseInt(d.trim(), 10))
    .filter((d) => d >= 1 && d <= 7)
    .sort((a, b) => a - b);
  if (days.length === 0) return "—";
  const contiguous = days.every((day, index) => index === 0 || day === days[index - 1] + 1);
  if (contiguous && days.length > 2) {
    return `${DAY_LABELS[days[0] - 1]}–${DAY_LABELS[days[days.length - 1] - 1]}`;
  }
  return days.map((d) => DAY_LABELS[d - 1]).join(", ");
}

/** Renders a minute count the way a support lead reads it. */
function formatMinutes(minutes: number): string {
  if (minutes < 60) return `${minutes}m`;
  if (minutes % 60 === 0 && minutes < 1440) return `${minutes / 60}h`;
  if (minutes < 1440) return `${Math.floor(minutes / 60)}h ${minutes % 60}m`;
  const days = Math.floor(minutes / 1440);
  const hours = Math.floor((minutes % 1440) / 60);
  return hours ? `${days}d ${hours}h` : `${days}d`;
}

export default function AdminSlaPoliciesPage() {
  const policiesQuery = useQuery({
    queryKey: ["admin", "sla-policies"],
    queryFn: () => apiFetch<SlaPolicy[]>("/sla/policies"),
  });

  const calendarsQuery = useQuery({
    queryKey: ["admin", "sla-calendars"],
    queryFn: () => apiFetch<BusinessCalendar[]>("/sla/calendars"),
    retry: false,
  });

  const policies = policiesQuery.data;
  const calendars = calendarsQuery.data ?? [];

  return (
    <div className="space-y-8">
      <PageHeader
        title="SLA policies"
        description="Response and resolution targets, and the working-hours calendars they are measured against"
      />

      <section>
        <h2 className="mb-3 flex items-center gap-2 font-heading text-base font-semibold text-ink">
          <Shield className="h-4 w-4 text-ink-muted" aria-hidden />
          Policies
        </h2>

        {policiesQuery.isLoading && <SkeletonTable rows={4} />}
        {policiesQuery.isError && (
          <ErrorState message="Could not load policies." onRetry={() => policiesQuery.refetch()} />
        )}
        {!policiesQuery.isLoading && !policiesQuery.isError && policies?.length === 0 && (
          <EmptyState icon={Shield} title="No policies" description="No SLA policies configured." />
        )}
        {!policiesQuery.isLoading && !policiesQuery.isError && policies && policies.length > 0 && (
          <div className="overflow-x-auto rounded-lg border border-border bg-surface">
            <table className="w-full text-sm">
              <caption className="sr-only">Configured SLA policies</caption>
              <thead className="border-b border-border bg-surface-subtle">
                <tr>
                  <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">Name</th>
                  <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">Priority</th>
                  <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">First response</th>
                  <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">Resolution</th>
                  <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">Warn at</th>
                  <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">Escalate after</th>
                  <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">Clock</th>
                  <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">Active</th>
                </tr>
              </thead>
              <tbody>
                {policies.map((policy) => (
                  <tr key={policy.id} className="border-b border-border last:border-0 hover:bg-surface-subtle">
                    <td className="px-4 py-3 text-ink">{policy.name}</td>
                    <td className="px-4 py-3">
                      {policy.priority ? (
                        <PriorityBadge priority={policy.priority as TicketPriority} />
                      ) : (
                        <span className="text-xs text-ink-subtle">Any</span>
                      )}
                    </td>
                    <td className="px-4 py-3 font-mono text-xs">{formatMinutes(policy.firstResponseMinutes)}</td>
                    <td className="px-4 py-3 font-mono text-xs">{formatMinutes(policy.resolutionMinutes)}</td>
                    <td className="px-4 py-3 font-mono text-xs">{policy.warningThresholdPercent}%</td>
                    <td className="px-4 py-3 font-mono text-xs">
                      {formatMinutes(policy.escalationMinutes)} past breach
                    </td>
                    <td className="px-4 py-3">
                      {policy.businessHoursOnly ? (
                        <span
                          className="inline-flex items-center gap-1.5 rounded-full bg-primary-subtle px-2 py-0.5 text-xs text-primary"
                          title={policy.businessCalendarName ?? undefined}
                        >
                          <CalendarClock className="h-3 w-3" aria-hidden />
                          Business hours
                        </span>
                      ) : (
                        <span className="inline-flex items-center gap-1.5 rounded-full bg-surface-subtle px-2 py-0.5 text-xs text-ink-muted">
                          <Clock className="h-3 w-3" aria-hidden />
                          24/7
                        </span>
                      )}
                    </td>
                    <td className="px-4 py-3 text-ink-muted">{policy.active ? "Yes" : "No"}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section>
        <h2 className="mb-1 flex items-center gap-2 font-heading text-base font-semibold text-ink">
          <CalendarClock className="h-4 w-4 text-ink-muted" aria-hidden />
          Business calendars
        </h2>
        <p className="mb-3 text-sm text-ink-muted">
          Business-hours policies only consume time inside these windows, so a ticket raised on a
          Friday evening is not counted as breached over the weekend.
        </p>

        {calendarsQuery.isLoading && <SkeletonTable rows={2} />}
        {calendarsQuery.isError && (
          <ErrorState
            message="Could not load business calendars."
            onRetry={() => calendarsQuery.refetch()}
          />
        )}
        {!calendarsQuery.isLoading && !calendarsQuery.isError && calendars.length === 0 && (
          <EmptyState
            icon={CalendarClock}
            title="No calendars"
            description="No business calendars configured; every policy runs on a 24/7 clock."
          />
        )}
        {calendars.length > 0 && (
          <div className="overflow-x-auto rounded-lg border border-border bg-surface">
            <table className="w-full text-sm">
              <caption className="sr-only">Business-hours calendars</caption>
              <thead className="border-b border-border bg-surface-subtle">
                <tr>
                  <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">Name</th>
                  <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">Timezone</th>
                  <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">Working days</th>
                  <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">Hours</th>
                  <th scope="col" className="px-4 py-3 text-left font-medium text-ink-muted">Holidays</th>
                </tr>
              </thead>
              <tbody>
                {calendars.map((calendar) => (
                  <tr key={calendar.id} className="border-b border-border last:border-0 hover:bg-surface-subtle">
                    <td className="px-4 py-3 text-ink">{calendar.name}</td>
                    <td className="px-4 py-3 font-mono text-xs text-ink-muted">{calendar.timezone}</td>
                    <td className="px-4 py-3 text-ink-muted">{formatWorkDays(calendar.workDays)}</td>
                    <td className="px-4 py-3 font-mono text-xs">
                      {formatMinuteOfDay(calendar.workStartMinute)}–{formatMinuteOfDay(calendar.workEndMinute)}
                    </td>
                    <td className="px-4 py-3 text-ink-muted">
                      {calendar.holidays?.length
                        ? `${calendar.holidays.length} observed`
                        : "None"}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}
