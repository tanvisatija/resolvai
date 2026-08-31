"use client";

import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { apiFetch } from "@/lib/api";
import type { AiConfig } from "@/lib/types";
import { PageHeader } from "@/components/PageHeader";
import { ErrorState } from "@/components/ErrorState";
import { SkeletonCard } from "@/components/Skeleton";
import { Button } from "@/components/ui/Button";
import { useState } from "react";

export default function AdminAiConfigPage() {
  const queryClient = useQueryClient();
  const [timeout, setTimeout] = useState<number | "">("");

  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["admin", "ai-config"],
    queryFn: () => apiFetch<AiConfig>("/admin/ai-config"),
  });

  const updateConfig = useMutation({
    mutationFn: (body: Partial<AiConfig>) =>
      apiFetch<AiConfig>("/admin/ai-config", { method: "PATCH", body }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["admin", "ai-config"] });
    },
  });

  if (isLoading) return <SkeletonCard />;
  if (isError || !data) {
    return (
      <ErrorState message="Could not load AI config." onRetry={() => refetch()} />
    );
  }

  return (
    <div className="max-w-lg">
      <PageHeader title="AI configuration" description="Manage AI provider settings" />

      <div className="rounded-lg border border-border bg-surface p-6 space-y-4">
        <dl className="space-y-3 text-sm">
          <div className="flex justify-between">
            <dt className="text-ink-muted">Provider</dt>
            <dd className="text-ink font-medium">{data.provider}</dd>
          </div>
          <div className="flex justify-between">
            <dt className="text-ink-muted">Enabled</dt>
            <dd className="text-ink">{data.enabled ? "Yes" : "No"}</dd>
          </div>
          {data.model && (
            <div className="flex justify-between">
              <dt className="text-ink-muted">Model</dt>
              <dd className="text-ink font-mono text-xs">{data.model}</dd>
            </div>
          )}
          <div className="flex justify-between">
            <dt className="text-ink-muted">Timeout</dt>
            <dd className="text-ink font-mono">{data.timeoutMs ?? 5000}ms</dd>
          </div>
          <div className="flex justify-between">
            <dt className="text-ink-muted">Fallback</dt>
            <dd className="text-ink">{data.fallbackEnabled ? "Enabled" : "Disabled"}</dd>
          </div>
        </dl>

        <div className="pt-4 border-t border-border space-y-3">
          <label htmlFor="timeout" className="text-sm font-medium text-ink">
            Update timeout (ms)
          </label>
          <input
            id="timeout"
            type="number"
            value={timeout}
            onChange={(e) =>
              setTimeout(e.target.value ? Number(e.target.value) : "")
            }
            className="w-full rounded-md border border-border px-3 py-2 text-sm"
            placeholder={String(data.timeoutMs ?? 5000)}
          />
          <Button
            variant="secondary"
            onClick={() => {
              if (typeof timeout === "number") {
                updateConfig.mutate({ timeoutMs: timeout });
              }
            }}
            loading={updateConfig.isPending}
            disabled={typeof timeout !== "number"}
          >
            Save timeout
          </Button>
        </div>
      </div>
    </div>
  );
}
