import type { UserRole } from "./types";
import {
  LayoutDashboard,
  Ticket,
  BookOpen,
  Bell,
  Settings,
  Inbox,
  UserPlus,
  BarChart3,
  Users,
  Shield,
  Route,
  FileSearch,
  Bot,
  HeartPulse,
  Gauge,
  Layers,
} from "lucide-react";
import type { LucideIcon } from "lucide-react";

export interface NavItem {
  label: string;
  href: string;
  icon: LucideIcon;
  roles: UserRole[];
}

export const NAV_ITEMS: NavItem[] = [
  // Customer portal
  { label: "Dashboard", href: "/portal", icon: LayoutDashboard, roles: ["CUSTOMER"] },
  { label: "My Tickets", href: "/portal/tickets", icon: Ticket, roles: ["CUSTOMER"] },
  { label: "New Ticket", href: "/portal/tickets/new", icon: Ticket, roles: ["CUSTOMER"] },
  { label: "Knowledge Base", href: "/portal/kb", icon: BookOpen, roles: ["CUSTOMER"] },
  { label: "Notifications", href: "/portal/notifications", icon: Bell, roles: ["CUSTOMER"] },
  { label: "Settings", href: "/portal/settings", icon: Settings, roles: ["CUSTOMER"] },

  // Engineer
  { label: "Work Queue", href: "/engineer", icon: Inbox, roles: ["ENGINEER"] },
  { label: "Unassigned", href: "/engineer/unassigned", icon: UserPlus, roles: ["ENGINEER"] },
  { label: "Knowledge Base", href: "/portal/kb", icon: BookOpen, roles: ["ENGINEER"] },
  { label: "Notifications", href: "/portal/notifications", icon: Bell, roles: ["ENGINEER"] },
  { label: "Settings", href: "/portal/settings", icon: Settings, roles: ["ENGINEER"] },

  // Manager
  { label: "Operations", href: "/manager", icon: Gauge, roles: ["MANAGER"] },
  { label: "Team Queue", href: "/manager/team-queue", icon: Layers, roles: ["MANAGER"] },
  { label: "SLA Center", href: "/manager/sla", icon: Shield, roles: ["MANAGER"] },
  { label: "Workload", href: "/manager/workload", icon: Users, roles: ["MANAGER"] },
  { label: "Analytics", href: "/manager/analytics", icon: BarChart3, roles: ["MANAGER"] },
  { label: "Knowledge Base", href: "/manager/kb", icon: BookOpen, roles: ["MANAGER"] },
  { label: "Notifications", href: "/portal/notifications", icon: Bell, roles: ["MANAGER"] },
  { label: "Settings", href: "/portal/settings", icon: Settings, roles: ["MANAGER"] },

  // Admin
  { label: "Users", href: "/admin/users", icon: Users, roles: ["ADMIN"] },
  { label: "Teams & Skills", href: "/admin/teams", icon: Layers, roles: ["ADMIN"] },
  { label: "SLA Policies", href: "/admin/sla-policies", icon: Shield, roles: ["ADMIN"] },
  { label: "Routing Rules", href: "/admin/routing", icon: Route, roles: ["ADMIN"] },
  { label: "Audit Explorer", href: "/admin/audit", icon: FileSearch, roles: ["ADMIN"] },
  { label: "AI Config", href: "/admin/ai-config", icon: Bot, roles: ["ADMIN"] },
  { label: "Health", href: "/admin/health", icon: HeartPulse, roles: ["ADMIN"] },
  { label: "Operations", href: "/manager", icon: Gauge, roles: ["ADMIN"] },
  { label: "Work Queue", href: "/engineer", icon: Inbox, roles: ["ADMIN"] },
];

export function getNavForRole(role: UserRole): NavItem[] {
  return NAV_ITEMS.filter((item) => item.roles.includes(role));
}

export function getAreaPrefix(role: UserRole): string {
  switch (role) {
    case "CUSTOMER":
      return "/portal";
    case "ENGINEER":
      return "/engineer";
    case "MANAGER":
      return "/manager";
    case "ADMIN":
      return "/admin";
    default:
      return "/portal";
  }
}

export function ticketDetailPath(role: UserRole, ticketId: string): string {
  if (role === "CUSTOMER") return `/portal/tickets/${ticketId}`;
  if (role === "ENGINEER" || role === "ADMIN") return `/engineer/tickets/${ticketId}`;
  return `/manager/team-queue?ticket=${ticketId}`;
}
