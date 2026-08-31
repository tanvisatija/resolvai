import { describe, expect, it } from "vitest";
import { EMPTY_FILTERS, toTicketQuery, type TicketFilters } from "./TicketFilterBar";

describe("toTicketQuery", () => {
  it("omits empty filters so the request carries no blank parameters", () => {
    const query = toTicketQuery(EMPTY_FILTERS, 0, 25);

    expect(query.q).toBeUndefined();
    expect(query.status).toBeUndefined();
    expect(query.priority).toBeUndefined();
    expect(query.slaStatus).toBeUndefined();
    expect(query.unassigned).toBeUndefined();
    expect(query.page).toBe(0);
    expect(query.size).toBe(25);
  });

  it("passes through the filters that are set", () => {
    const filters: TicketFilters = {
      q: "login",
      status: "NEW,TRIAGED",
      priority: "URGENT",
      slaStatus: "BREACHED",
      unassigned: true,
      sort: "priority,desc",
    };

    expect(toTicketQuery(filters, 2, 50)).toEqual({
      q: "login",
      status: "NEW,TRIAGED",
      priority: "URGENT",
      slaStatus: "BREACHED",
      unassigned: true,
      sort: "priority,desc",
      page: 2,
      size: 50,
    });
  });

  it("sends unassigned only when it is switched on", () => {
    // `false` would still narrow the query server-side, so it must be dropped rather than sent.
    expect(toTicketQuery({ ...EMPTY_FILTERS, unassigned: false }, 0, 20).unassigned)
      .toBeUndefined();
    expect(toTicketQuery({ ...EMPTY_FILTERS, unassigned: true }, 0, 20).unassigned)
      .toBe(true);
  });

  it("defaults to newest-first ordering", () => {
    expect(toTicketQuery(EMPTY_FILTERS, 0, 20).sort).toBe("createdAt,desc");
  });
});
