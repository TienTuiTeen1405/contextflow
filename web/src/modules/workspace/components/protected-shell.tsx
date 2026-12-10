"use client";

import { usePathname, useRouter } from "next/navigation";
import { useEffect, useRef, type ReactNode } from "react";
import { FolderKanban, Settings } from "lucide-react";
import { Skeleton } from "@/components/feedback";
import {
  DashboardShell,
  type DashboardNavItem,
} from "@/components/layouts/dashboard-shell";
import { ROUTES } from "@/lib/routes";
import { useCurrentUser } from "@/modules/account";
import { useWorkspaceUi } from "@/store/workspace-ui.store";

export function ProtectedShell({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const isAdminRoute = pathname === "/admin" || pathname.startsWith("/admin/");
  const isProjectWorkspace = /^\/projects\/[^/]+$/.test(pathname);
  const sidebarCollapsed = useWorkspaceUi((state) => state.sidebarCollapsed);
  const setSidebarCollapsed = useWorkspaceUi(
    (state) => state.setSidebarCollapsed,
  );
  const toggleSidebar = useWorkspaceUi((state) => state.toggleSidebar);
  const prevIsWorkspaceRef = useRef(false);

  useEffect(() => {
    if (isProjectWorkspace && !prevIsWorkspaceRef.current) {
      setSidebarCollapsed(true);
    }
    prevIsWorkspaceRef.current = isProjectWorkspace;
  }, [isProjectWorkspace, setSidebarCollapsed]);

  const authMode = useWorkspaceUi((state) => state.authMode);

  const {
    data: currentUser,
    isLoading: userLoading,
    isError: userOffline,
  } = useCurrentUser();

  const isAdminUser = !userLoading && currentUser?.role === "ADMIN";

  useEffect(() => {
    if (isAdminUser && !isAdminRoute) {
      router.replace(ROUTES.admin());
    }
  }, [isAdminUser, isAdminRoute, router]);

  // Admins operate solely inside AdminConsole (/admin) without User Workspace chrome.
  if (isAdminUser) {
    if (!isAdminRoute) {
      return (
        <div className="mx-auto max-w-4xl space-y-4 px-6 py-12">
          <Skeleton className="h-10 w-64 rounded-xl" />
          <Skeleton className="h-48 w-full rounded-2xl" />
        </div>
      );
    }
    return <>{children}</>;
  }

  const navItems: DashboardNavItem[] = [
    {
      href: ROUTES.projects,
      label: "Dự án",
      icon: <FolderKanban size={18} />,
      active:
        pathname === ROUTES.projects ||
        pathname.startsWith(`${ROUTES.projects}/`),
    },
    {
      href: ROUTES.settings(),
      label: "Cài đặt tài khoản",
      icon: <Settings size={18} />,
      active: pathname === "/settings" || pathname.startsWith("/settings/"),
    },
  ];

  return (
    <DashboardShell
      homeHref={ROUTES.home}
      navItems={navItems}
      sidebarCollapsed={sidebarCollapsed}
      onToggleSidebar={toggleSidebar}
      authMode={authMode}
      userDisplayName={currentUser?.displayName ?? null}
      userStatus={currentUser?.status ?? null}
      userLoading={userLoading}
      userOffline={userOffline}
      workspaceMode={isProjectWorkspace}
    >
      {children}
    </DashboardShell>
  );
}
