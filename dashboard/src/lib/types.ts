export type UserRole =
  | "CUSTOMER"
  | "ENGINEER"
  | "MANAGER"
  | "ADMIN"
  | "API";

/** Map backend role names to dashboard roles. */
export function normalizeRole(role: string): UserRole {
  switch (role) {
    case "CUSTOMER":
      return "CUSTOMER";
    case "SUPPORT_ENGINEER":
    case "ENGINEER":
      return "ENGINEER";
    case "SUPPORT_MANAGER":
    case "MANAGER":
      return "MANAGER";
    case "ADMINISTRATOR":
    case "ADMIN":
      return "ADMIN";
    default:
      return "CUSTOMER";
  }
}

export interface User {
  id: string;
  email: string;
  role: UserRole;
  firstName?: string;
  lastName?: string;
  organizationName?: string;
}

export interface AuthResponse {
  accessToken: string;
  expiresIn: number;
  user: User;
}

export interface ApiError {
  timestamp: string;
  status: number;
  code: string;
  message: string;
  fieldErrors?: { field: string; message: string }[];
  correlationId?: string;
  details?: Record<string, unknown>;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export type TicketStatus =
  | "NEW"
  | "TRIAGED"
  | "ASSIGNED"
  | "IN_PROGRESS"
  | "WAITING_FOR_CUSTOMER"
  | "WAITING_ON_CUSTOMER"
  | "WAITING_FOR_INTERNAL_TEAM"
  | "RESOLVED"
  | "CLOSED"
  | "ESCALATED"
  | "DUPLICATE";

export type TicketPriority = "LOW" | "MEDIUM" | "HIGH" | "URGENT";

export type SlaState = "ON_TRACK" | "AT_RISK" | "BREACHED" | "PAUSED" | "MET";

export interface Ticket {
  id: string;
  ticketKey: string;
  title: string;
  description?: string;
  status: TicketStatus;
  priority: TicketPriority;
  category?: string;
  product?: string;
  impact?: string;
  assignedTo?: string;
  assignedToName?: string;
  teamId?: string;
  teamName?: string;
  requesterId?: string;
  requesterName?: string;
  createdAt: string;
  updatedAt: string;
  firstResponseDeadline?: string;
  resolutionDeadline?: string;
  slaState?: SlaState;
  classificationExplanation?: string;
  version?: number;
  tags?: string[];
}

export interface TicketMessage {
  id: string;
  ticketId: string;
  type: "PUBLIC_REPLY" | "INTERNAL_NOTE" | "SYSTEM" | "SYSTEM_EVENT";
  body: string;
  authorId?: string;
  authorName?: string;
  createdAt: string;
}

export interface SlaStatus {
  ticketId: string;
  firstResponseState: SlaState;
  resolutionState: SlaState;
  firstResponseDeadline?: string;
  resolutionDeadline?: string;
  firstResponseRemainingMs?: number;
  resolutionRemainingMs?: number;
  /** Set while the SLA clock is stopped pending a customer reply. */
  pausedAt?: string;
  pausedMillis?: number;
  escalatedAt?: string;
  escalationLevel?: number;
  policyName?: string;
  businessHoursOnly?: boolean;
  calendarName?: string;
  events?: SlaEvent[];
}

export interface SlaEvent {
  id: string;
  type: string;
  timestamp: string;
  description?: string;
}

export interface KnowledgeArticle {
  id: string;
  title: string;
  summary?: string;
  content?: string;
  category?: string;
  status: "DRAFT" | "PUBLISHED" | "ARCHIVED" | "REVIEW";
  helpfulCount?: number;
  notHelpfulCount?: number;
  updatedAt: string;
  createdAt: string;
}

export interface Notification {
  id: string;
  type: string;
  title: string;
  body?: string;
  read: boolean;
  createdAt: string;
  ticketId?: string;
  link?: string;
}

export interface SearchResult {
  type: "ticket" | "article" | "customer";
  id: string;
  title: string;
  subtitle?: string;
  url: string;
}

export interface Team {
  id: string;
  name: string;
  description?: string;
  memberCount?: number;
}

export interface SlaPolicy {
  id: string;
  name: string;
  priority: TicketPriority;
  category?: string;
  customerTier?: string;
  firstResponseMinutes: number;
  resolutionMinutes: number;
  warningThresholdPercent: number;
  escalationMinutes: number;
  businessHoursOnly: boolean;
  businessCalendarId?: string;
  businessCalendarName?: string;
  active: boolean;
}

/** Working-hours definition a business-hours SLA policy is measured against. */
export interface BusinessCalendar {
  id: string;
  name: string;
  timezone: string;
  /** Minutes from local midnight: 540 = 09:00. */
  workStartMinute: number;
  workEndMinute: number;
  /** ISO day numbers, comma separated. "1,2,3,4,5" is Mon-Fri. */
  workDays: string;
  holidays: string[];
  active: boolean;
}

export interface RoutingRule {
  id: string;
  name: string;
  priority: number;
  conditions: string;
  targetTeamId?: string;
  active: boolean;
}

export interface AuditEntry {
  id: string;
  action: string;
  actorId?: string;
  actorEmail?: string;
  resourceType: string;
  resourceId?: string;
  timestamp: string;
  details?: string;
}

export interface AiConfig {
  provider: string;
  enabled: boolean;
  model?: string;
  timeoutMs?: number;
  fallbackEnabled?: boolean;
}

export interface HealthSummary {
  status: string;
  components?: Record<string, { status: string; details?: string }>;
}

export interface AnalyticsOverview {
  totalTickets: number;
  openTickets: number;
  resolvedToday: number;
  slaCompliancePercent: number;
  avgFirstResponseMinutes: number;
  avgResolutionMinutes: number;
  atRiskCount: number;
  breachedCount: number;
  avgResolutionHours: number;
  avgSatisfaction: number;
  satisfactionResponses: number;
}

export interface CsatSummary {
  averageRating: number;
  ratedCount: number;
  responseRatePercent: number;
  promoters: number;
  detractors: number;
}

export interface EngineerPerformance {
  engineerId: string;
  name: string;
  email: string;
  assigned: number;
  resolved: number;
  breached: number;
  slaCompliancePercent: number;
  avgResolutionHours: number;
  avgSatisfaction: number;
}

export interface TrendPoint {
  date: string;
  created: number;
  resolved: number;
  breached: number;
}

export interface CategoryBreakdown {
  category: string;
  total: number;
  resolved: number;
  breached: number;
  avgResolutionHours: number;
}

export interface TicketAttachment {
  id: string;
  fileName: string;
  contentType: string;
  fileSize: number;
  uploadedById?: string;
  uploadedByName?: string;
  createdAt: string;
}

/** One ticket's outcome inside a bulk operation. */
export interface BulkOutcome {
  ticketId: string;
  success: boolean;
  error?: string;
}

export interface BulkResult {
  requested: number;
  succeeded: number;
  failed: number;
  outcomes: BulkOutcome[];
}

/** Manager SLA queue row (at-risk / breached). */
export interface SlaQueueEntry {
  id: string;
  ticketKey: string;
  title: string;
  status: TicketStatus;
  priority: TicketPriority;
  firstResponseStatus: SlaState;
  resolutionStatus: SlaState;
  firstResponseDeadline?: string;
  resolutionDeadline?: string;
  assignedEngineerId?: string;
  assignedEngineerName?: string;
  teamName?: string;
  createdAt: string;
}

export interface DuplicateCandidate {
  id: string;
  ticketKey: string;
  title: string;
  similarity: number;
  status: TicketStatus;
}

export interface AiSuggestion {
  type: string;
  title: string;
  content: string;
  confidence?: number;
}

export interface AssignmentHistory {
  id: string;
  assignedTo?: string;
  assignedToName?: string;
  teamId?: string;
  teamName?: string;
  reason?: string;
  createdAt: string;
}
