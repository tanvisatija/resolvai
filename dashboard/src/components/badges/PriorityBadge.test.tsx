import { describe, it, expect } from "vitest";
import { render, screen } from "@testing-library/react";
import { PriorityBadge } from "@/components/badges/PriorityBadge";

describe("PriorityBadge", () => {
  it("renders urgent priority", () => {
    render(<PriorityBadge priority="URGENT" />);
    expect(screen.getByText("Urgent")).toBeInTheDocument();
  });

  it("has accessible label", () => {
    render(<PriorityBadge priority="HIGH" />);
    expect(screen.getByLabelText("Priority: High")).toBeInTheDocument();
  });
});
