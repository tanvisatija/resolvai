"use client";

import { useQuery } from "@tanstack/react-query";
import { apiFetch } from "@/lib/api";
import type { Team } from "@/lib/types";
import { PageHeader } from "@/components/PageHeader";
import { ErrorState } from "@/components/ErrorState";
import { SkeletonTable } from "@/components/Skeleton";
import { EmptyState } from "@/components/EmptyState";
import { Layers } from "lucide-react";

export default function AdminTeamsPage() {
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["admin", "teams"],
    queryFn: () => apiFetch<Team[]>("/teams"),
  });

  return (
    <div>
      <PageHeader title="Teams & skills" description="Manage support teams" />

      {isLoading && <SkeletonTable rows={5} />}
      {isError && (
        <ErrorState message="Could not load teams." onRetry={() => refetch()} />
      )}
      {!isLoading && !isError && data?.length === 0 && (
        <EmptyState icon={Layers} title="No teams" description="No teams configured." />
      )}
      {!isLoading && !isError && data && data.length > 0 && (
        <ul className="space-y-3">
          {data.map((team) => (
            <li
              key={team.id}
              className="rounded-lg border border-border bg-surface p-4"
            >
              <h2 className="font-heading text-base font-semibold text-ink">
                {team.name}
              </h2>
              {team.description && (
                <p className="mt-1 text-sm text-ink-muted">{team.description}</p>
              )}
              {team.memberCount !== undefined && (
                <p className="mt-2 text-xs text-ink-subtle">
                  {team.memberCount} members
                </p>
              )}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
