"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ApiRequestError, apiFetch, apiFetchBlob, saveBlob } from "@/lib/api";
import type { TicketAttachment } from "@/lib/types";
import { Button } from "@/components/ui/Button";
import { formatRelativeTime } from "@/lib/utils";
import { useRef, useState } from "react";
import { Download, FileText, Paperclip, Trash2, Upload } from "lucide-react";

const MAX_UPLOAD_BYTES = 10 * 1024 * 1024;

function formatSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

interface AttachmentPanelProps {
  ticketId: string;
  /** Whether the current viewer may remove other people's files. */
  canManage: boolean;
}

export function AttachmentPanel({ ticketId, canManage }: AttachmentPanelProps) {
  const queryClient = useQueryClient();
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [error, setError] = useState<string | null>(null);

  const attachmentsQuery = useQuery({
    queryKey: ["ticket-attachments", ticketId],
    queryFn: () => apiFetch<TicketAttachment[]>(`/tickets/${ticketId}/attachments`),
    retry: false,
  });

  const upload = useMutation({
    mutationFn: async (file: File) => {
      const form = new FormData();
      form.append("file", file);
      return apiFetch<TicketAttachment>(`/tickets/${ticketId}/attachments`, {
        method: "POST",
        body: form,
      });
    },
    onSuccess: () => {
      setError(null);
      queryClient.invalidateQueries({ queryKey: ["ticket-attachments", ticketId] });
    },
    onError: (err) => {
      setError(
        err instanceof ApiRequestError ? err.message : "Upload failed. Please try again."
      );
    },
  });

  const remove = useMutation({
    mutationFn: (attachmentId: string) =>
      apiFetch<void>(`/tickets/${ticketId}/attachments/${attachmentId}`, {
        method: "DELETE",
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["ticket-attachments", ticketId] });
    },
    onError: (err) => {
      setError(
        err instanceof ApiRequestError ? err.message : "Could not remove attachment."
      );
    },
  });

  function handleFile(event: React.ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    // Reset immediately so re-picking the same file still fires a change event.
    event.target.value = "";
    if (!file) return;
    if (file.size > MAX_UPLOAD_BYTES) {
      setError(`"${file.name}" is larger than the 10MB limit.`);
      return;
    }
    setError(null);
    upload.mutate(file);
  }

  /**
   * Downloads through the API client rather than a plain link: the endpoint needs the bearer
   * token, which an <a href> cannot carry.
   */
  async function download(attachment: TicketAttachment) {
    try {
      setError(null);
      const { blob, fileName } = await apiFetchBlob(
        `/tickets/${ticketId}/attachments/${attachment.id}`
      );
      saveBlob(blob, fileName ?? attachment.fileName);
    } catch {
      setError(`Could not download "${attachment.fileName}".`);
    }
  }

  const attachments = attachmentsQuery.data ?? [];

  return (
    <section className="rounded-lg border border-border bg-surface p-4">
      <div className="mb-3 flex items-center justify-between">
        <h3 className="flex items-center gap-2 text-sm font-medium text-ink">
          <Paperclip className="h-4 w-4" aria-hidden />
          Attachments
          {attachments.length > 0 && (
            <span className="text-ink-muted">({attachments.length})</span>
          )}
        </h3>
        <div>
          <input
            ref={fileInputRef}
            type="file"
            className="sr-only"
            onChange={handleFile}
            aria-label="Choose a file to attach"
          />
          <Button
            variant="secondary"
            onClick={() => fileInputRef.current?.click()}
            disabled={upload.isPending}
          >
            <Upload className="mr-1.5 h-3.5 w-3.5" aria-hidden />
            {upload.isPending ? "Uploading…" : "Attach file"}
          </Button>
        </div>
      </div>

      {error && (
        <p role="alert" className="mb-3 rounded border border-danger/30 bg-danger/10 px-3 py-2 text-xs text-danger">
          {error}
        </p>
      )}

      {attachmentsQuery.isLoading && (
        <p className="text-xs text-ink-muted">Loading attachments…</p>
      )}

      {!attachmentsQuery.isLoading && attachments.length === 0 && (
        <p className="text-xs text-ink-muted">
          No files attached. Screenshots and logs help engineers resolve tickets faster.
        </p>
      )}

      <ul className="space-y-1.5">
        {attachments.map((attachment) => (
          <li
            key={attachment.id}
            className="flex items-center gap-3 rounded border border-border bg-surface-subtle px-3 py-2"
          >
            <FileText className="h-4 w-4 shrink-0 text-ink-muted" aria-hidden />
            <div className="min-w-0 flex-1">
              <p className="truncate text-sm text-ink" title={attachment.fileName}>
                {attachment.fileName}
              </p>
              <p className="text-xs text-ink-muted">
                {formatSize(attachment.fileSize)}
                {attachment.uploadedByName ? ` · ${attachment.uploadedByName}` : ""}
                {` · ${formatRelativeTime(attachment.createdAt)}`}
              </p>
            </div>
            <button
              type="button"
              onClick={() => download(attachment)}
              className="rounded p-1.5 text-ink-muted hover:bg-surface hover:text-ink"
              aria-label={`Download ${attachment.fileName}`}
            >
              <Download className="h-4 w-4" aria-hidden />
            </button>
            {canManage && (
              <button
                type="button"
                onClick={() => remove.mutate(attachment.id)}
                disabled={remove.isPending}
                className="rounded p-1.5 text-ink-muted hover:bg-danger/10 hover:text-danger disabled:opacity-50"
                aria-label={`Remove ${attachment.fileName}`}
              >
                <Trash2 className="h-4 w-4" aria-hidden />
              </button>
            )}
          </li>
        ))}
      </ul>
    </section>
  );
}
