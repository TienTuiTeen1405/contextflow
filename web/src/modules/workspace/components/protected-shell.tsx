"use client";

import { usePathname } from "next/navigation";
import type { ReactNode } from "react";
import { FolderKanban, Settings } from "lucide-react";
import {
  DashboardShell,
  type DashboardNavItem,
} from "@/components/layouts/dashboard-shell";
import { ROUTES } from "@/lib/routes";
import { useCurrentUser } from "@/modules/account";
import { useWorkspaceUi } from "@/store/workspace-ui.store";

export function ProtectedShell({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const sidebarCollapsed = useWorkspaceUi((state) => state.sidebarCollapsed);
  const toggleSidebar = useWorkspaceUi((state) => state.toggleSidebar);
  const authMode = useWorkspaceUi((state) => state.authMode);
  const setCommandPaletteOpen = useWorkspaceUi(
    (state) => state.setCommandPaletteOpen,
  );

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
      active:
        pathname === "/settings" || pathname.startsWith("/settings/"),
    },
  ];

  return (
    <DashboardShell
      homeHref={ROUTES.home}
      navItems={navItems}
      sidebarCollapsed={sidebarCollapsed}
      onToggleSidebar={toggleSidebar}
      onOpenSearch={() => setCommandPaletteOpen(true)}
      authMode={authMode}
      userDisplayName={currentUser?.displayName ?? null}
      userStatus={currentUser?.status ?? null}
      userLoading={userLoading}
      userOffline={userOffline}
    >
      {children}
    </DashboardShell>
  );
}
