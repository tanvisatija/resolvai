import type { Page, Ticket, TicketMessage, TicketStatus, TicketPriority, SlaState } from "./types";

/** Backend list item shape. */
export interface BackendTicketSummary {
  id: string;
  ticketKey: string;
  title: string;
  status: string;
  priority: string;
  category?: string;
  assignedEngineerId?: string;
  createdAt: string;
  version?: number;
}

/** Backend detail shape (nested summary). */
export interface BackendTicketDetail {
  summary: BackendTicketSummary;
  description?: string;
  product?: string;
  impact?: string;
  firstResponseDeadline?: string;
  resolutionDeadline?: string;
  firstResponseAt?: string;
  resolvedAt?: string;
  closedAt?: string;
  classificationExplanation?: string;
  assignmentExplanation?: string;
  tags?: string[] | Set<string>;
  slaFirstResponseStatus?: string;
  slaResolutionStatus?: string;
}

export interface BackendMessageDto {
  id: string;
  messageType: string;
  authorId?: string;
  authorName?: string;
  content: string;
  createdAt: string;
}

function asStatus(value: string): TicketStatus {
  if (value === "WAITING_ON_CUSTOMER") return "WAITING_FOR_CUSTOMER";
  return value as TicketStatus;
}

function asPriority(value: string): TicketPriority {
  return value as TicketPriority;
}

function asSla(value?: string): SlaState | undefined {
  if (!value) return undefined;
  return value as SlaState;
}

export function normalizeTicketSummary(raw: BackendTicketSummary): Ticket {
  return {
    id: raw.id,
    ticketKey: raw.ticketKey,
    title: raw.title,
    status: asStatus(raw.status),
    priority: asPriority(raw.priority),
    category: raw.category,
    assignedTo: raw.assignedEngineerId,
    createdAt: raw.createdAt,
    updatedAt: raw.createdAt,
    version: raw.version,
  };
}

export function normalizeTicketDetail(raw: BackendTicketDetail | Ticket | BackendTicketSummary): Ticket {
  if ("summary" in raw && raw.summary) {
    const detail = raw as BackendTicketDetail;
    const base = normalizeTicketSummary(detail.summary);
    const tags = detail.tags
      ? Array.isArray(detail.tags)
        ? detail.tags
        : Array.from(detail.tags as Set<string>)
      : undefined;
    return {
      ...base,
      description: detail.description,
      product: detail.product,
      impact: detail.impact,
      firstResponseDeadline: detail.firstResponseDeadline,
      resolutionDeadline: detail.resolutionDeadline,
      classificationExplanation: detail.classificationExplanation,
      tags,
      slaState:
        asSla(detail.slaResolutionStatus) ?? asSla(detail.slaFirstResponseStatus),
    };
  }

  if ("ticketKey" in raw && "id" in raw && !("description" in raw && "summary" in raw)) {
    // Already flat Ticket, or summary-shaped
    const maybe = raw as Ticket & BackendTicketSummary;
    if (maybe.status) {
      return {
        ...maybe,
        status: asStatus(String(maybe.status)),
        priority: asPriority(String(maybe.priority)),
        updatedAt: maybe.updatedAt ?? maybe.createdAt,
      };
    }
  }

  return raw as Ticket;
}

export function normalizeTicketPage(
  page: Page<BackendTicketSummary | BackendTicketDetail | Ticket>
): Page<Ticket> {
  return {
    ...page,
    content: page.content.map((item) => normalizeTicketDetail(item)),
  };
}

export function normalizeMessage(raw: BackendMessageDto | TicketMessage): TicketMessage {
  if ("messageType" in raw) {
    const dto = raw as BackendMessageDto;
    return {
      id: dto.id,
      ticketId: "",
      type: dto.messageType as TicketMessage["type"],
      body: dto.content,
      authorId: dto.authorId,
      authorName: dto.authorName,
      createdAt: dto.createdAt,
    };
  }
  return raw as TicketMessage;
}

export function toBackendMessageBody(input: {
  type: "PUBLIC_REPLY" | "INTERNAL_NOTE";
  body: string;
}): { messageType: string; content: string } {
  return { messageType: input.type, content: input.body };
}
