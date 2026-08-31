"use client";

import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { apiFetch, buildQuery } from "@/lib/api";
import type { KnowledgeArticle, Page } from "@/lib/types";
import { PageHeader } from "@/components/PageHeader";
import { EmptyState } from "@/components/EmptyState";
import { ErrorState } from "@/components/ErrorState";
import { SkeletonTable } from "@/components/Skeleton";
import { Button } from "@/components/ui/Button";
import { BookOpen } from "lucide-react";
import Link from "next/link";
import { useState } from "react";

export default function ManagerKbPage() {
  const queryClient = useQueryClient();
  const [showCreate, setShowCreate] = useState(false);
  const [title, setTitle] = useState("");
  const [content, setContent] = useState("");

  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["knowledge-articles", "manager"],
    queryFn: () =>
      apiFetch<Page<KnowledgeArticle>>(
        `/knowledge-articles${buildQuery({ size: 100 })}`
      ),
  });

  const createArticle = useMutation({
    mutationFn: () =>
      apiFetch<KnowledgeArticle>("/knowledge-articles", {
        method: "POST",
        body: { title, content, summary: content.slice(0, 200) },
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["knowledge-articles"] });
      setShowCreate(false);
      setTitle("");
      setContent("");
    },
  });

  const publishArticle = useMutation({
    mutationFn: (id: string) =>
      apiFetch(`/knowledge-articles/${id}/publish`, { method: "POST" }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["knowledge-articles"] });
    },
  });

  return (
    <div>
      <PageHeader
        title="Knowledge base management"
        description="Create, edit, and publish articles"
        actions={
          <Button onClick={() => setShowCreate(!showCreate)}>
            {showCreate ? "Cancel" : "New article"}
          </Button>
        }
      />

      {showCreate && (
        <form
          onSubmit={(e) => {
            e.preventDefault();
            createArticle.mutate();
          }}
          className="mb-6 rounded-lg border border-border bg-surface p-6 space-y-4"
        >
          <input
            placeholder="Title"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            className="w-full rounded-md border border-border px-3 py-2 text-sm"
            required
          />
          <textarea
            placeholder="Content"
            value={content}
            onChange={(e) => setContent(e.target.value)}
            rows={6}
            className="w-full rounded-md border border-border px-3 py-2 text-sm"
            required
          />
          <Button type="submit" loading={createArticle.isPending}>
            Create draft
          </Button>
        </form>
      )}

      {isLoading && <SkeletonTable rows={4} />}
      {isError && (
        <ErrorState message="Could not load articles." onRetry={() => refetch()} />
      )}
      {!isLoading && !isError && data?.content.length === 0 && (
        <EmptyState
          icon={BookOpen}
          title="No articles"
          description="Create your first knowledge base article."
          actionLabel="New article"
          onAction={() => setShowCreate(true)}
        />
      )}
      {!isLoading && !isError && data && data.content.length > 0 && (
        <ul className="space-y-3">
          {data.content.map((article) => (
            <li
              key={article.id}
              className="flex items-center justify-between rounded-lg border border-border bg-surface p-4"
            >
              <div>
                <Link
                  href={`/portal/kb/${article.id}`}
                  className="font-heading text-base font-semibold text-primary hover:underline"
                >
                  {article.title}
                </Link>
                <p className="text-xs text-ink-subtle mt-1">{article.status}</p>
              </div>
              {article.status === "DRAFT" && (
                <Button
                  variant="secondary"
                  onClick={() => publishArticle.mutate(article.id)}
                  loading={publishArticle.isPending}
                >
                  Publish
                </Button>
              )}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
