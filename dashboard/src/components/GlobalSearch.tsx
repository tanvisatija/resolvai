"use client";

import { useState, useRef, useEffect } from "react";
import { Search } from "lucide-react";
import { useQuery } from "@tanstack/react-query";
import { apiFetch, buildQuery } from "@/lib/api";
import { useDebounce } from "@/lib/hooks/use-debounce";
import type { Page, SearchResult } from "@/lib/types";
import Link from "next/link";
import { cn } from "@/lib/utils";

export function GlobalSearch() {
  const [query, setQuery] = useState("");
  const [open, setOpen] = useState(false);
  const debounced = useDebounce(query, 300);
  const containerRef = useRef<HTMLDivElement>(null);

  const { data, isFetching } = useQuery({
    queryKey: ["search", debounced],
    queryFn: () =>
      apiFetch<Page<SearchResult>>(
        `/search${buildQuery({ q: debounced, size: 8 })}`
      ),
    enabled: debounced.length >= 2,
  });

  useEffect(() => {
    function handleClick(e: MouseEvent) {
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    }
    document.addEventListener("mousedown", handleClick);
    return () => document.removeEventListener("mousedown", handleClick);
  }, []);

  const results = data?.content ?? [];

  return (
    <div ref={containerRef} className="relative w-full max-w-md">
      <label htmlFor="global-search" className="sr-only">
        Search tickets and articles
      </label>
      <div className="relative">
        <Search
          className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-ink-subtle"
          aria-hidden="true"
        />
        <input
          id="global-search"
          type="search"
          placeholder="Search tickets, articles…"
          value={query}
          onChange={(e) => {
            setQuery(e.target.value);
            setOpen(true);
          }}
          onFocus={() => setOpen(true)}
          className="w-full rounded-md border border-border bg-surface-subtle py-2 pl-9 pr-3 text-sm text-ink placeholder:text-ink-subtle focus-visible:outline-none focus-visible:ring-[var(--focus-ring)]"
        />
      </div>

      {open && debounced.length >= 2 && (
        <div
          className="absolute z-50 mt-1 w-full rounded-lg border border-border bg-surface shadow-md max-h-80 overflow-y-auto"
          role="listbox"
          aria-label="Search results"
        >
          {isFetching && (
            <p className="px-4 py-3 text-sm text-ink-muted">Searching…</p>
          )}
          {!isFetching && results.length === 0 && (
            <p className="px-4 py-3 text-sm text-ink-muted">No results found</p>
          )}
          {results.map((result) => (
            <Link
              key={`${result.type}-${result.id}`}
              href={result.url}
              role="option"
              className={cn(
                "block px-4 py-3 hover:bg-surface-subtle border-b border-border last:border-0 focus-visible:outline-none focus-visible:bg-surface-subtle"
              )}
              onClick={() => {
                setOpen(false);
                setQuery("");
              }}
            >
              <span className="text-xs uppercase text-ink-subtle">{result.type}</span>
              <p className="text-sm font-medium text-ink">{result.title}</p>
              {result.subtitle && (
                <p className="text-xs text-ink-muted truncate">{result.subtitle}</p>
              )}
            </Link>
          ))}
        </div>
      )}
    </div>
  );
}
