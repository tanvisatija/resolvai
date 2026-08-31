"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { cn } from "@/lib/utils";
import { getNavForRole } from "@/lib/nav";
import { useAuth } from "@/lib/auth";
import { ChevronLeft, ChevronRight } from "lucide-react";
import { useState } from "react";

export function Sidebar() {
  const { user } = useAuth();
  const pathname = usePathname();
  const [collapsed, setCollapsed] = useState(false);

  if (!user) return null;

  const items = getNavForRole(user.role);
  const seen = new Set<string>();
  const uniqueItems = items.filter((item) => {
    if (seen.has(item.href)) return false;
    seen.add(item.href);
    return true;
  });

  return (
    <aside
      className={cn(
        "flex flex-col border-r border-border bg-surface transition-all duration-normal shrink-0",
        collapsed ? "w-sidebar-collapsed" : "w-sidebar"
      )}
      aria-label="Main navigation"
    >
      <div className="flex h-topbar items-center justify-between border-b border-border px-4">
        {!collapsed && (
          <Link href="/" className="font-heading text-sm font-semibold text-primary">
            ResolveAI
          </Link>
        )}
        <button
          type="button"
          onClick={() => setCollapsed(!collapsed)}
          className="rounded-md p-1.5 text-ink-muted hover:bg-surface-subtle focus-visible:outline-none focus-visible:ring-[var(--focus-ring)]"
          aria-label={collapsed ? "Expand sidebar" : "Collapse sidebar"}
        >
          {collapsed ? <ChevronRight className="h-4 w-4" /> : <ChevronLeft className="h-4 w-4" />}
        </button>
      </div>

      <nav className="flex-1 overflow-y-auto p-2">
        <ul className="space-y-1">
          {uniqueItems.map((item) => {
            const active =
              pathname === item.href ||
              (item.href !== "/portal" &&
                item.href !== "/engineer" &&
                item.href !== "/manager" &&
                pathname.startsWith(item.href));
            const Icon = item.icon;
            return (
              <li key={item.href}>
                <Link
                  href={item.href}
                  className={cn(
                    "flex items-center gap-3 rounded-md px-3 py-2 text-sm font-medium transition-colors focus-visible:outline-none focus-visible:ring-[var(--focus-ring)]",
                    active
                      ? "bg-primary-subtle text-primary"
                      : "text-ink-muted hover:bg-surface-subtle hover:text-ink"
                  )}
                  aria-current={active ? "page" : undefined}
                  title={collapsed ? item.label : undefined}
                >
                  <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                  {!collapsed && <span>{item.label}</span>}
                </Link>
              </li>
            );
          })}
        </ul>
      </nav>
    </aside>
  );
}
