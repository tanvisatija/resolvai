"use client";

import { useAuth } from "@/lib/auth";
import { useWebSocket, type WsConnectionState } from "@/lib/ws";
import { GlobalSearch } from "@/components/GlobalSearch";
import { Bell, LogOut, User, Wifi, WifiOff } from "lucide-react";
import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { apiFetch, buildQuery } from "@/lib/api";
import type { Page, Notification } from "@/lib/types";
import { useState, useRef, useEffect } from "react";
import { cn, labelize } from "@/lib/utils";

function ConnectionIndicator({ state }: { state: WsConnectionState }) {
  const config = {
    connected: { icon: Wifi, label: "Connected", className: "text-teal" },
    connecting: { icon: Wifi, label: "Connecting…", className: "text-amber" },
    disconnected: { icon: WifiOff, label: "Disconnected", className: "text-ink-subtle" },
  }[state];
  const Icon = config.icon;
  return (
    <span
      className={cn("flex items-center gap-1.5 text-xs", config.className)}
      aria-live="polite"
      title={config.label}
    >
      <Icon className="h-3.5 w-3.5" aria-hidden="true" />
      <span className="hidden lg:inline">{config.label}</span>
    </span>
  );
}

export function Topbar() {
  const { user, logout, getAccessToken } = useAuth();
  const connectionState = useWebSocket(getAccessToken());
  const [menuOpen, setMenuOpen] = useState(false);
  const menuRef = useRef<HTMLDivElement>(null);

  const { data: notifications } = useQuery({
    queryKey: ["notifications", "unread-count"],
    queryFn: () =>
      apiFetch<Page<Notification>>(
        `/notifications${buildQuery({ size: 1, read: false })}`
      ),
    enabled: !!user,
  });

  const unreadCount = notifications?.totalElements ?? 0;

  useEffect(() => {
    function handleClick(e: MouseEvent) {
      if (menuRef.current && !menuRef.current.contains(e.target as Node)) {
        setMenuOpen(false);
      }
    }
    document.addEventListener("mousedown", handleClick);
    return () => document.removeEventListener("mousedown", handleClick);
  }, []);

  if (!user) return null;

  return (
    <header className="flex h-topbar items-center gap-4 border-b border-border bg-surface px-4 lg:px-6">
      <div className="flex-1">
        <GlobalSearch />
      </div>

      <ConnectionIndicator state={connectionState} />

      <Link
        href="/portal/notifications"
        className="relative rounded-md p-2 text-ink-muted hover:bg-surface-subtle focus-visible:outline-none focus-visible:ring-[var(--focus-ring)]"
        aria-label={`Notifications${unreadCount ? `, ${unreadCount} unread` : ""}`}
      >
        <Bell className="h-5 w-5" />
        {unreadCount > 0 && (
          <span className="absolute -top-0.5 -right-0.5 flex h-4 w-4 items-center justify-center rounded-sm bg-danger text-[10px] font-medium text-white">
            {unreadCount > 9 ? "9+" : unreadCount}
          </span>
        )}
      </Link>

      <div ref={menuRef} className="relative">
        <button
          type="button"
          onClick={() => setMenuOpen(!menuOpen)}
          className="flex items-center gap-2 rounded-md px-2 py-1.5 text-sm hover:bg-surface-subtle focus-visible:outline-none focus-visible:ring-[var(--focus-ring)]"
          aria-expanded={menuOpen}
          aria-haspopup="menu"
        >
          <User className="h-4 w-4 text-ink-muted" aria-hidden="true" />
          <span className="hidden sm:inline text-ink">
            {user.firstName ?? user.email}
          </span>
          <span className="hidden md:inline text-xs text-ink-subtle">
            {labelize(user.role)}
          </span>
        </button>

        {menuOpen && (
          <div
            role="menu"
            className="absolute right-0 z-50 mt-1 w-48 rounded-lg border border-border bg-surface py-1 shadow-md"
          >
            <Link
              href="/portal/settings"
              role="menuitem"
              className="flex items-center gap-2 px-4 py-2 text-sm text-ink hover:bg-surface-subtle"
              onClick={() => setMenuOpen(false)}
            >
              <User className="h-4 w-4" aria-hidden="true" />
              Settings
            </Link>
            <button
              type="button"
              role="menuitem"
              onClick={() => {
                setMenuOpen(false);
                logout();
              }}
              className="flex w-full items-center gap-2 px-4 py-2 text-sm text-danger hover:bg-surface-subtle"
            >
              <LogOut className="h-4 w-4" aria-hidden="true" />
              Sign out
            </button>
          </div>
        )}
      </div>
    </header>
  );
}
