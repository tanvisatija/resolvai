"use client";

import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { apiFetch } from "@/lib/api";
import type { KnowledgeArticle } from "@/lib/types";
import { normalizeArticle } from "@/lib/knowledge";
import { PageHeader } from "@/components/PageHeader";
import { ErrorState } from "@/components/ErrorState";
import { SkeletonCard } from "@/components/Skeleton";
import { Button } from "@/components/ui/Button";
import { use } from "react";
import Link from "next/link";

export default function ArticleDetailPage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = use(params);
  const queryClient = useQueryClient();

  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["knowledge-article", id],
    queryFn: async () => {
      const raw = await apiFetch<KnowledgeArticle>(`/knowledge-articles/${id}`);
      return normalizeArticle(raw);
    },
  });

  const feedback = useMutation({
    mutationFn: (helpful: boolean) =>
      apiFetch(`/knowledge-articles/${id}/feedback`, {
        method: "POST",
        body: { helpful },
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["knowledge-article", id] });
    },
  });

  if (isLoading) return <SkeletonCard />;
  if (isError || !data) {
    return (
      <ErrorState message="Could not load article." onRetry={() => refetch()} />
    );
  }

  return (
    <article>
      <PageHeader title={data.title} />
      <div className="rounded-lg border border-border bg-surface p-6">
        {data.category && (
          <p className="text-xs text-ink-subtle mb-4">{data.category}</p>
        )}
        <div
          className="prose prose-sm max-w-none text-ink"
          dangerouslySetInnerHTML={{
            __html: data.content ?? data.summary ?? "",
          }}
        />
        <div className="mt-8 pt-6 border-t border-border flex items-center gap-4">
          <span className="text-sm text-ink-muted">Was this helpful?</span>
          <Button
            variant="secondary"
            onClick={() => feedback.mutate(true)}
            loading={feedback.isPending}
          >
            Yes
          </Button>
          <Button
            variant="ghost"
            onClick={() => feedback.mutate(false)}
            disabled={feedback.isPending}
          >
            No
          </Button>
        </div>
      </div>
      <Link
        href="/portal/kb"
        className="inline-block mt-6 text-sm text-primary hover:underline"
      >
        ← Back to knowledge base
      </Link>
    </article>
  );
}
