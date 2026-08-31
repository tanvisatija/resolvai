"use client";

import { useEffect, useState } from "react";
import { useDebounce } from "@/lib/hooks/use-debounce";
import { Search, X } from "lucide-react";

export interface TicketFilters {
  q: string;
  status: string;
  priority: string;
  slaStatus: string;
  unassigned: boolean;
  sort: string;
}

export const EMPTY_FILTERS: TicketFilters = {
  q: "",
  status: "",
  priority: "",
  slaStatus: "",
  unassigned: false,
  sort: "createdAt,desc",
};

const STATUS_OPTIONS = [
  { value: "", label: "Any status" },
  { value: "NEW,TRIAGED", label: "Awaiting triage" },
  { value: "ASSIGNED", label: "Assigned" },
  { value: "IN_PROGRESS", label: "In progress" },
  { value: "WAITING_FOR_CUSTOMER", label: "Waiting on customer" },
  { value: "WAITING_FOR_INTERNAL_TEAM", label: "Waiting on internal team" },
  { value: "ESCALATED", label: "Escalated" },
  { value: "RESOLVED", label: "Resolved" },
  { value: "CLOSED", label: "Closed" },
];

const PRIORITY_OPTIONS = [
  { value: "", label: "Any priority" },
  { value: "URGENT", label: "Urgent" },
  { value: "HIGH", label: "High" },
  { value: "MEDIUM", label: "Medium" },
  { value: "LOW", label: "Low" },
];

const SLA_OPTIONS = [
  { value: "", label: "Any SLA state" },
  { value: "AT_RISK", label: "At risk" },
  { value: "BREACHED", label: "Breached" },
  { value: "PAUSED", label: "Clock paused" },
  { value: "ON_TRACK", label: "On track" },
];

const SORT_OPTIONS = [
  { value: "createdAt,desc", label: "Newest first" },
  { value: "createdAt,asc", label: "Oldest first" },
  { value: "priority,desc", label: "Highest priority" },
  { value: "resolutionDeadline,asc", label: "Deadline soonest" },
  { value: "updatedAt,desc", label: "Recently updated" },
];

const selectClass =
  "rounded-md border border-border bg-surface px-3 py-2 text-sm text-ink focus-visible:outline-none focus-visible:ring-[var(--focus-ring)]";

interface TicketFilterBarProps {
  filters: TicketFilters;
  onChange: (filters: TicketFilters) => void;
  /** Hidden on the customer portal, where every ticket is already theirs. */
  showAssignmentFilter?: boolean;
}

export function TicketFilterBar({
  filters,
  onChange,
  showAssignmentFilter = true,
}: TicketFilterBarProps) {
  // The search box is uncontrolled-ish: typing updates locally and only reaches the query after
  // the debounce, so each keystroke does not fire a request.
  const [searchText, setSearchText] = useState(filters.q);
  const debouncedSearch = useDebounce(searchText, 300);

  useEffect(() => {
    if (debouncedSearch !== filters.q) {
      onChange({ ...filters, q: debouncedSearch });
    }
    // `filters` is intentionally excluded: this effect only reacts to the debounced text.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [debouncedSearch]);

  const isFiltered =
    filters.q !== "" ||
    filters.status !== "" ||
    filters.priority !== "" ||
    filters.slaStatus !== "" ||
    filters.unassigned;

  function reset() {
    setSearchText("");
    onChange(EMPTY_FILTERS);
  }

  return (
    <div className="mb-4 flex flex-wrap items-center gap-2">
      <div className="relative min-w-[16rem] flex-1">
        <Search
          className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-ink-subtle"
          aria-hidden
        />
        <input
          type="search"
          value={searchText}
          onChange={(event) => setSearchText(event.target.value)}
          placeholder="Search key, title, or description…"
          aria-label="Search tickets"
          className="w-full rounded-md border border-border bg-surface py-2 pl-9 pr-3 text-sm text-ink placeholder:text-ink-subtle focus-visible:outline-none focus-visible:ring-[var(--focus-ring)]"
        />
      </div>

      <select
        value={filters.status}
        onChange={(event) => onChange({ ...filters, status: event.target.value })}
        aria-label="Filter by status"
        className={selectClass}
      >
        {STATUS_OPTIONS.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>

      <select
        value={filters.priority}
        onChange={(event) => onChange({ ...filters, priority: event.target.value })}
        aria-label="Filter by priority"
        className={selectClass}
      >
        {PRIORITY_OPTIONS.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>

      <select
        value={filters.slaStatus}
        onChange={(event) => onChange({ ...filters, slaStatus: event.target.value })}
        aria-label="Filter by SLA state"
        className={selectClass}
      >
        {SLA_OPTIONS.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>

      <select
        value={filters.sort}
        onChange={(event) => onChange({ ...filters, sort: event.target.value })}
        aria-label="Sort tickets"
        className={selectClass}
      >
        {SORT_OPTIONS.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>

      {showAssignmentFilter && (
        <label className="flex cursor-pointer items-center gap-2 rounded-md border border-border bg-surface px-3 py-2 text-sm text-ink">
          <input
            type="checkbox"
            checked={filters.unassigned}
            onChange={(event) => onChange({ ...filters, unassigned: event.target.checked })}
            className="h-4 w-4 rounded border-border"
          />
          Unassigned only
        </label>
      )}

      {isFiltered && (
        <button
          type="button"
          onClick={reset}
          className="inline-flex items-center gap-1.5 rounded-md px-3 py-2 text-sm text-ink-muted hover:bg-surface-subtle hover:text-ink"
        >
          <X className="h-3.5 w-3.5" aria-hidden />
          Clear
        </button>
      )}
    </div>
  );
}

/** Maps the filter state onto the query parameters the tickets endpoint expects. */
export function toTicketQuery(filters: TicketFilters, page: number, size: number) {
  return {
    q: filters.q || undefined,
    status: filters.status || undefined,
    priority: filters.priority || undefined,
    slaStatus: filters.slaStatus || undefined,
    unassigned: filters.unassigned ? true : undefined,
    sort: filters.sort || undefined,
    page,
    size,
  };
}
