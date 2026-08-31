/** Convert relative range tokens (e.g. "30d") or pass-through ISO strings to Instant ISO. */
export function toIsoRangeStart(from: string | undefined, fallbackDays = 30): string {
  if (!from || from.trim() === "") {
    return new Date(Date.now() - fallbackDays * 86_400_000).toISOString();
  }
  const relative = /^(\d+)([dhms])$/i.exec(from.trim());
  if (relative) {
    const amount = Number(relative[1]);
    const unit = relative[2].toLowerCase();
    const ms =
      unit === "d"
        ? amount * 86_400_000
        : unit === "h"
          ? amount * 3_600_000
          : unit === "m"
            ? amount * 60_000
            : amount * 1000;
    return new Date(Date.now() - ms).toISOString();
  }
  const parsed = Date.parse(from);
  if (!Number.isNaN(parsed)) {
    return new Date(parsed).toISOString();
  }
  return new Date(Date.now() - fallbackDays * 86_400_000).toISOString();
}

export function toIsoRangeEnd(to?: string): string {
  if (!to || to.trim() === "") {
    return new Date().toISOString();
  }
  const parsed = Date.parse(to);
  if (!Number.isNaN(parsed)) {
    return new Date(parsed).toISOString();
  }
  return new Date().toISOString();
}

export function analyticsDateQuery(fromToken = "30d", toToken?: string): { from: string; to: string } {
  return {
    from: toIsoRangeStart(fromToken),
    to: toIsoRangeEnd(toToken),
  };
}
