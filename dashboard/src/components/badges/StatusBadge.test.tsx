import { describe, it, expect } from "vitest";
import { render, screen } from "@testing-library/react";
import { StatusBadge } from "@/components/badges/StatusBadge";

describe("StatusBadge", () => {
  it("renders status label", () => {
    render(<StatusBadge status="IN_PROGRESS" />);
    expect(screen.getByText("In Progress")).toBeInTheDocument();
  });

  it("has accessible label", () => {
    render(<StatusBadge status="RESOLVED" />);
    expect(screen.getByLabelText("Status: Resolved")).toBeInTheDocument();
  });

  it("renders new status", () => {
    render(<StatusBadge status="NEW" />);
    expect(screen.getByText("New")).toBeInTheDocument();
  });
});
