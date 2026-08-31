import { AppShell } from "@/components/layout/AppShell";

export default function PortalLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <AppShell roles={["CUSTOMER", "ENGINEER", "MANAGER", "ADMIN"]}>
      {children}
    </AppShell>
  );
}
