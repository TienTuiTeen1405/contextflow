"use client";

import { usePathname } from "next/navigation";
import { useEffect, useRef, type ReactNode } from "react";
import { FolderKanban, Settings, Shield } from "lucide-react";
import {
  DashboardShell,
  type DashboardNavItem,
} from "@/components/layouts/dashboard-shell";
import { ROUTES } from "@/lib/routes";
import { useCurrentUser } from "@/modules/account";
import { useWorkspaceUi } from "@/store/workspace-ui.store";

export function ProtectedShell({ children }: { children: ReactNode }) {
  const pathname = usePathname();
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
    ...(currentUser?.role === "ADMIN"
      ? [
          {
            href: ROUTES.admin(),
            label: "Quản trị",
            icon: <Shield size={18} />,
            active: pathname === "/admin" || pathname.startsWith("/admin/"),
          },
        ]
      : []),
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
