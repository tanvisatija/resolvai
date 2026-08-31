"use client";

import { cn, formatDuration } from "@/lib/utils";
import type { SlaState } from "@/lib/types";
import { useEffect, useState } from "react";

const stateStyles: Record<SlaState, string> = {
  ON_TRACK: "text-sla-on-track",
  AT_RISK: "text-sla-at-risk",
  BREACHED: "text-sla-breached",
  PAUSED: "text-sla-paused",
  MET: "text-sla-met",
};

const stateLabels: Record<SlaState, string> = {
  ON_TRACK: "On track",
  AT_RISK: "At risk",
  BREACHED: "Breached",
  PAUSED: "Paused",
  MET: "Met",
};

interface SlaTimerProps {
  label: string;
  deadline?: string;
  remainingMs?: number;
  state: SlaState;
  className?: string;
}

export function SlaTimer({
  label,
  deadline,
  remainingMs,
  state,
  className,
}: SlaTimerProps) {
  const [remaining, setRemaining] = useState(remainingMs ?? 0);

  useEffect(() => {
    if (remainingMs !== undefined) {
      setRemaining(remainingMs);
    } else if (deadline) {
      setRemaining(new Date(deadline).getTime() - Date.now());
    }
  }, [remainingMs, deadline]);

  useEffect(() => {
    if (state === "MET" || state === "PAUSED" || state === "BREACHED") return;
    const interval = setInterval(() => {
      if (deadline) {
        setRemaining(new Date(deadline).getTime() - Date.now());
      } else {
        setRemaining((r) => Math.max(0, r - 1000));
      }
    }, 1000);
    return () => clearInterval(interval);
  }, [deadline, state]);

  return (
    <div
      className={cn("flex flex-col gap-0.5", className)}
      aria-live="polite"
      aria-label={`${label}: ${stateLabels[state]}, ${formatDuration(remaining)} remaining`}
    >
      <span className="text-xs text-ink-muted">{label}</span>
      <span className={cn("font-mono text-sm font-semibold", stateStyles[state])}>
        {state === "MET"
          ? "Met"
          : state === "BREACHED"
            ? "Breached"
            : formatDuration(remaining)}
      </span>
      <span className={cn("text-xs", stateStyles[state])}>{stateLabels[state]}</span>
    </div>
  );
}
