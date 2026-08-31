"use client";

import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { useState } from "react";
import { useRouter } from "next/navigation";
import { useMutation, useQuery } from "@tanstack/react-query";
import { apiFetch, buildQuery } from "@/lib/api";
import type { DuplicateCandidate, KnowledgeArticle, Page } from "@/lib/types";
import {
  normalizeTicketDetail,
  type BackendTicketDetail,
  type BackendTicketSummary,
} from "@/lib/tickets";
import { ApiRequestError } from "@/lib/api";
import { normalizeArticle, normalizeArticlePage } from "@/lib/knowledge";
import { PageHeader } from "@/components/PageHeader";
import { Input } from "@/components/ui/Input";
import { Button } from "@/components/ui/Button";
import { useDebounce } from "@/lib/hooks/use-debounce";
import Link from "next/link";

const schema = z.object({
  title: z.string().min(5, "Title must be at least 5 characters"),
  description: z.string().min(20, "Please provide more detail (min 20 characters)"),
  product: z.string().min(1, "Product is required"),
  impact: z.enum(["LOW", "MEDIUM", "HIGH", "CRITICAL"]),
  affectedUsersCount: z.coerce.number().min(0).optional(),
});

type FormData = z.infer<typeof schema>;

interface CreateTicketResponse {
  ticket: BackendTicketDetail | { id: string; ticketKey: string; summary?: BackendTicketSummary };
  duplicateCandidates?: DuplicateCandidate[];
  suggestedArticles?: KnowledgeArticle[];
}

export default function CreateTicketPage() {
  const router = useRouter();
  const [step, setStep] = useState(1);
  const [duplicates, setDuplicates] = useState<DuplicateCandidate[]>([]);
  const [articles, setArticles] = useState<KnowledgeArticle[]>([]);
  const [error, setError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    watch,
    formState: { errors, isSubmitting },
  } = useForm<FormData>({
    resolver: zodResolver(schema),
    defaultValues: { impact: "MEDIUM", affectedUsersCount: 1 },
  });

  const title = watch("title");
  const description = watch("description");
  const debouncedTitle = useDebounce(title, 500);

  useQuery({
    queryKey: ["duplicates", debouncedTitle],
    queryFn: async () => {
      if (debouncedTitle.length < 5) return [];
      const data = await apiFetch<DuplicateCandidate[]>(
        `/search/duplicates${buildQuery({ q: debouncedTitle })}`
      );
      setDuplicates(data);
      return data;
    },
    enabled: debouncedTitle.length >= 5,
  });

  useQuery({
    queryKey: ["kb-suggestions", debouncedTitle],
    queryFn: async () => {
      if (debouncedTitle.length < 3) return [];
      const data = await apiFetch<Page<KnowledgeArticle>>(
        `/knowledge-articles${buildQuery({ q: debouncedTitle, size: 3 })}`
      );
      const normalized = normalizeArticlePage(data).content;
      setArticles(normalized);
      return normalized;
    },
    enabled: debouncedTitle.length >= 3,
  });

  const createTicket = useMutation({
    mutationFn: (body: FormData) =>
      apiFetch<CreateTicketResponse>("/tickets", {
        method: "POST",
        body: { ...body, channel: "WEB", tags: [] },
        headers: {
          "X-Idempotency-Key":
            typeof crypto !== "undefined" && "randomUUID" in crypto
              ? crypto.randomUUID()
              : `${Date.now()}-${Math.random().toString(16).slice(2)}`,
        },
      }),
    onSuccess: (data) => {
      const ticket = normalizeTicketDetail(data.ticket as BackendTicketDetail);
      if (data.suggestedArticles?.length) {
        setArticles(data.suggestedArticles.map((a) => normalizeArticle(a)));
      }
      router.push(`/portal/tickets/${ticket.id}`);
    },
    onError: (e) => {
      if (e instanceof ApiRequestError) setError(e.message);
      else setError("Failed to create ticket.");
    },
  });

  const onSubmit = (data: FormData) => {
    setError(null);
    if (step === 1) {
      setStep(2);
      return;
    }
    createTicket.mutate(data);
  };

  return (
    <div className="max-w-2xl">
      <PageHeader
        title="Create ticket"
        description={`Step ${step} of 2 — ${step === 1 ? "Describe your issue" : "Review and submit"}`}
      />

      {(duplicates.length > 0 || articles.length > 0) && step === 1 && (
        <aside className="mb-6 rounded-lg border border-border bg-surface-subtle p-4 space-y-4">
          {duplicates.length > 0 && (
            <div>
              <h2 className="text-sm font-medium text-ink mb-2">
                Similar open tickets
              </h2>
              <ul className="space-y-2">
                {duplicates.map((d) => (
                  <li key={d.id} className="text-sm">
                    <Link
                      href={`/portal/tickets/${d.id}`}
                      className="font-mono text-primary hover:underline"
                    >
                      {d.ticketKey}
                    </Link>
                    <span className="text-ink-muted"> — {d.title}</span>
                  </li>
                ))}
              </ul>
            </div>
          )}
          {articles.length > 0 && (
            <div>
              <h2 className="text-sm font-medium text-ink mb-2">
                Suggested articles
              </h2>
              <ul className="space-y-2">
                {articles.map((a) => (
                  <li key={a.id}>
                    <Link
                      href={`/portal/kb/${a.id}`}
                      className="text-sm text-primary hover:underline"
                    >
                      {a.title}
                    </Link>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </aside>
      )}

      <form
        onSubmit={handleSubmit(onSubmit)}
        className="rounded-lg border border-border bg-surface p-6 space-y-4"
        noValidate
      >
        {error && (
          <div className="rounded-md bg-danger-subtle p-3 text-sm text-danger" role="alert">
            {error}
          </div>
        )}

        {step === 1 && (
          <>
            <Input
              label="Title"
              error={errors.title?.message}
              {...register("title")}
            />
            <div className="flex flex-col gap-1.5">
              <label htmlFor="description" className="text-sm font-medium text-ink">
                Description
              </label>
              <textarea
                id="description"
                rows={6}
                className="rounded-md border border-border bg-surface px-3 py-2 text-sm focus-visible:outline-none focus-visible:ring-[var(--focus-ring)]"
                {...register("description")}
              />
              {errors.description && (
                <p className="text-xs text-danger">{errors.description.message}</p>
              )}
            </div>
            <Input
              label="Product"
              error={errors.product?.message}
              {...register("product")}
            />
            <div className="flex flex-col gap-1.5">
              <label htmlFor="impact" className="text-sm font-medium text-ink">
                Impact
              </label>
              <select
                id="impact"
                className="rounded-md border border-border bg-surface px-3 py-2 text-sm focus-visible:outline-none focus-visible:ring-[var(--focus-ring)]"
                {...register("impact")}
              >
                <option value="LOW">Low</option>
                <option value="MEDIUM">Medium</option>
                <option value="HIGH">High</option>
                <option value="CRITICAL">Critical</option>
              </select>
            </div>
            <Input
              label="Affected users (optional)"
              type="number"
              error={errors.affectedUsersCount?.message}
              {...register("affectedUsersCount")}
            />
          </>
        )}

        {step === 2 && (
          <div className="space-y-3 text-sm">
            <p><strong>Title:</strong> {title}</p>
            <p><strong>Description:</strong> {description}</p>
            <p className="text-ink-muted">
              Review your details before submitting. Our team will triage and
              respond according to SLA.
            </p>
          </div>
        )}

        <div className="flex justify-between pt-4">
          {step === 2 && (
            <Button type="button" variant="ghost" onClick={() => setStep(1)}>
              Back
            </Button>
          )}
          <Button
            type="submit"
            className="ml-auto"
            loading={isSubmitting || createTicket.isPending}
          >
            {step === 1 ? "Continue" : "Submit ticket"}
          </Button>
        </div>
      </form>
    </div>
  );
}
