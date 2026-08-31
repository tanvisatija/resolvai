import { describe, it, expect } from "vitest";
import { render, screen } from "@testing-library/react";
import { EmptyState } from "@/components/EmptyState";

describe("EmptyState", () => {
  it("renders title and description", () => {
    render(
      <EmptyState
        title="No tickets"
        description="Create your first ticket."
      />
    );
    expect(screen.getByText("No tickets")).toBeInTheDocument();
    expect(screen.getByText("Create your first ticket.")).toBeInTheDocument();
  });

  it("renders action link when provided", () => {
    render(
      <EmptyState
        title="Empty"
        actionLabel="Create"
        actionHref="/portal/tickets/new"
      />
    );
    expect(screen.getByRole("link", { name: "Create" })).toHaveAttribute(
      "href",
      "/portal/tickets/new"
    );
  });
});
