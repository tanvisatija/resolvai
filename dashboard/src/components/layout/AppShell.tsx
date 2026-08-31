"use client";

import { Sidebar } from "./Sidebar";
import { Topbar } from "./Topbar";
import { useAuth } from "@/lib/auth";
import { Skeleton } from "@/components/Skeleton";
import type { UserRole } from "@/lib/types";

interface AppShellProps {
  children: React.ReactNode;
  roles?: UserRole[];
}

export function AppShell({ children, roles }: AppShellProps) {
  const { user, isLoading } = useAuth();

  if (isLoading) {
    return (
      <div className="flex min-h-screen bg-canvas">
        <Skeleton className="w-sidebar h-screen" />
        <div className="flex-1 p-6 space-y-4">
          <Skeleton className="h-10 w-full" />
          <Skeleton className="h-64 w-full" />
        </div>
      </div>
    );
  }

  if (!user) return null;

  if (roles && !roles.includes(user.role)) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-canvas">
        <p className="text-ink-muted">You don&apos;t have access to this area.</p>
      </div>
    );
  }

  return (
    <div className="flex min-h-screen bg-canvas">
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:absolute focus:z-50 focus:p-4 focus:bg-surface focus:text-primary"
      >
        Skip to main content
      </a>
      <Sidebar />
      <div className="flex flex-1 flex-col min-w-0">
        <Topbar />
        <main
          id="main-content"
          className="flex-1 overflow-y-auto p-4 lg:p-6 max-w-content mx-auto w-full"
        >
          {children}
        </main>
      </div>
    </div>
  );
}
