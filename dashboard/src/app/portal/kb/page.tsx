"use client";

import { useQuery } from "@tanstack/react-query";
import { apiFetch, buildQuery } from "@/lib/api";
import type { KnowledgeArticle, Page } from "@/lib/types";
import { normalizeArticlePage } from "@/lib/knowledge";
import { PageHeader } from "@/components/PageHeader";
import { EmptyState } from "@/components/EmptyState";
import { ErrorState } from "@/components/ErrorState";
import { SkeletonTable } from "@/components/Skeleton";
import Link from "next/link";
import { BookOpen } from "lucide-react";
import { useState } from "react";
import { useDebounce } from "@/lib/hooks/use-debounce";

export default function KnowledgeBasePage() {
  const [query, setQuery] = useState("");
  const debounced = useDebounce(query, 300);

  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["knowledge-articles", debounced],
    queryFn: async () => {
      const page = await apiFetch<Page<KnowledgeArticle>>(
        `/knowledge-articles${buildQuery({ q: debounced || undefined, size: 50 })}`
      );
      return normalizeArticlePage(page);
    },
  });

  return (
    <div>
      <PageHeader
        title="Knowledge base"
        description="Search articles for answers to common questions"
      />

      <div className="mb-6">
        <label htmlFor="kb-search" className="sr-only">
          Search articles
        </label>
        <input
          id="kb-search"
          type="search"
          placeholder="Search articles…"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          className="w-full max-w-lg rounded-md border border-border bg-surface px-4 py-2 text-sm focus-visible:outline-none focus-visible:ring-[var(--focus-ring)]"
        />
      </div>

      {isLoading && <SkeletonTable rows={4} />}
      {isError && (
        <ErrorState message="Could not load articles." onRetry={() => refetch()} />
      )}
      {!isLoading && !isError && data?.content.length === 0 && (
        <EmptyState
          icon={BookOpen}
          title="No articles found"
          description={
            query
              ? "Try a different search term."
              : "No published articles are available yet."
          }
        />
      )}
      {!isLoading && !isError && data && data.content.length > 0 && (
        <ul className="space-y-3">
          {data.content.map((article) => (
            <li key={article.id}>
              <Link
                href={`/portal/kb/${article.id}`}
                className="block rounded-lg border border-border bg-surface p-4 hover:bg-surface-subtle transition-colors focus-visible:outline-none focus-visible:ring-[var(--focus-ring)]"
              >
                <h2 className="font-heading text-base font-semibold text-ink">
                  {article.title}
                </h2>
                {article.summary && (
                  <p className="mt-1 text-sm text-ink-muted line-clamp-2">
                    {article.summary}
                  </p>
                )}
                {article.category && (
                  <span className="mt-2 inline-block text-xs text-ink-subtle">
                    {article.category}
                  </span>
                )}
              </Link>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
