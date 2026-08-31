import { describe, it, expect, vi, afterEach } from "vitest";
import { analyticsDateQuery, toIsoRangeStart } from "./date-range";

describe("date-range", () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it("converts 30d relative token to ISO Instant", () => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date("2026-08-28T12:00:00.000Z"));
    expect(toIsoRangeStart("30d")).toBe("2026-07-29T12:00:00.000Z");
  });

  it("builds analytics query with ISO from/to", () => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date("2026-08-28T12:00:00.000Z"));
    const range = analyticsDateQuery("7d");
    expect(range.from).toBe("2026-08-21T12:00:00.000Z");
    expect(range.to).toBe("2026-08-28T12:00:00.000Z");
  });
});
