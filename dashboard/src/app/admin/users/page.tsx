"use client";

import { useQuery } from "@tanstack/react-query";
import { apiFetch, buildQuery } from "@/lib/api";
import type { Page, User } from "@/lib/types";
import { PageHeader } from "@/components/PageHeader";
import { ErrorState } from "@/components/ErrorState";
import { SkeletonTable } from "@/components/Skeleton";
import { EmptyState } from "@/components/EmptyState";
import { Users } from "lucide-react";
import { labelize } from "@/lib/utils";

export default function AdminUsersPage() {
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["admin", "users"],
    queryFn: () =>
      apiFetch<Page<User>>(`/users${buildQuery({ size: 100 })}`),
  });

  return (
    <div>
      <PageHeader title="Users" description="Manage user accounts and roles" />

      {isLoading && <SkeletonTable rows={8} />}
      {isError && (
        <ErrorState message="Could not load users." onRetry={() => refetch()} />
      )}
      {!isLoading && !isError && data?.content.length === 0 && (
        <EmptyState icon={Users} title="No users" description="No users found." />
      )}
      {!isLoading && !isError && data && data.content.length > 0 && (
        <div className="overflow-x-auto rounded-lg border border-border bg-surface">
          <table className="w-full text-sm">
            <thead className="bg-surface-subtle border-b border-border">
              <tr>
                <th className="px-4 py-3 text-left font-medium text-ink-muted">Email</th>
                <th className="px-4 py-3 text-left font-medium text-ink-muted">Name</th>
                <th className="px-4 py-3 text-left font-medium text-ink-muted">Role</th>
              </tr>
            </thead>
            <tbody>
              {data.content.map((user) => (
                <tr key={user.id} className="border-b border-border last:border-0 hover:bg-surface-subtle">
                  <td className="px-4 py-3 text-ink">{user.email}</td>
                  <td className="px-4 py-3 text-ink-muted">
                    {[user.firstName, user.lastName].filter(Boolean).join(" ") || "—"}
                  </td>
                  <td className="px-4 py-3">
                    <span className="rounded-sm bg-primary-subtle px-2 py-0.5 text-xs font-medium text-primary">
                      {labelize(user.role)}
                    </span>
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
