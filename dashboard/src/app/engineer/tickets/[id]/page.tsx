"use client";

import { TicketDetailView } from "@/components/tickets/TicketDetailView";
import { use } from "react";

export default function EngineerTicketDetailPage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = use(params);
  return <TicketDetailView ticketId={id} mode="engineer" />;
}
