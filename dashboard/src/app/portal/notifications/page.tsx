"use client";

import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { apiFetch, buildQuery } from "@/lib/api";
import type { Notification, Page } from "@/lib/types";
import { PageHeader } from "@/components/PageHeader";
import { EmptyState } from "@/components/EmptyState";
import { ErrorState } from "@/components/ErrorState";
import { SkeletonTable } from "@/components/Skeleton";
import { Button } from "@/components/ui/Button";
import { formatRelativeTime } from "@/lib/utils";
import { Bell } from "lucide-react";
import Link from "next/link";

export default function NotificationsPage() {
  const queryClient = useQueryClient();

  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["notifications"],
    queryFn: () =>
      apiFetch<Page<Notification>>(
        `/notifications${buildQuery({ size: 50, sort: "createdAt,desc" })}`
      ),
  });

  const markAllRead = useMutation({
    mutationFn: () =>
      apiFetch("/notifications/read-all", { method: "POST" }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["notifications"] });
    },
  });

  const markRead = useMutation({
    mutationFn: (id: string) =>
      apiFetch(`/notifications/${id}/read`, { method: "PATCH" }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["notifications"] });
    },
  });

  return (
    <div>
      <PageHeader
        title="Notifications"
        actions={
          data && data.totalElements > 0 ? (
            <Button
              variant="secondary"
              onClick={() => markAllRead.mutate()}
              loading={markAllRead.isPending}
            >
              Mark all read
            </Button>
          ) : undefined
        }
      />

      {isLoading && <SkeletonTable rows={5} />}
      {isError && (
        <ErrorState
          message="Could not load notifications."
          onRetry={() => refetch()}
        />
      )}
      {!isLoading && !isError && data?.content.length === 0 && (
        <EmptyState
          icon={Bell}
          title="No notifications"
          description="You're all caught up."
        />
      )}
      {!isLoading && !isError && data && data.content.length > 0 && (
        <ul className="space-y-2" aria-live="polite">
          {data.content.map((n) => (
            <li
              key={n.id}
              className={`rounded-lg border p-4 ${
                n.read
                  ? "border-border bg-surface"
                  : "border-primary/20 bg-primary-subtle"
              }`}
            >
              <div className="flex items-start justify-between gap-4">
                <div>
                  <p className="text-sm font-medium text-ink">{n.title}</p>
                  {n.body && (
                    <p className="mt-1 text-sm text-ink-muted">{n.body}</p>
                  )}
                  <time
                    className="mt-2 block font-mono text-xs text-ink-subtle"
                    dateTime={n.createdAt}
                  >
                    {formatRelativeTime(n.createdAt)}
                  </time>
                </div>
                <div className="flex gap-2 shrink-0">
                  {n.ticketId && (
                    <Link
                      href={`/portal/tickets/${n.ticketId}`}
                      className="text-xs text-primary hover:underline"
                    >
                      View ticket
                    </Link>
                  )}
                  {!n.read && (
                    <button
                      type="button"
                      onClick={() => markRead.mutate(n.id)}
                      className="text-xs text-ink-muted hover:text-ink"
                    >
                      Mark read
                    </button>
                  )}
                </div>
              </div>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
