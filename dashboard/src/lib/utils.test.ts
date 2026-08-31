import { describe, it, expect } from "vitest";
import { formatDuration, labelize } from "@/lib/utils";

describe("utils", () => {
  it("formatDuration formats hours and minutes", () => {
    expect(formatDuration(3660000)).toBe("1h 1m");
    expect(formatDuration(60000)).toBe("1m");
    expect(formatDuration(0)).toBe("0m");
  });

  it("labelize converts snake_case to title case", () => {
    expect(labelize("IN_PROGRESS")).toBe("In Progress");
    expect(labelize("WAITING_ON_CUSTOMER")).toBe("Waiting On Customer");
  });
});
