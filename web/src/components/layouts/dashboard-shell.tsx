"use client";

import Link from "next/link";
import { useEffect, useState, type ReactNode } from "react";
import {
  Menu,
  PanelLeftClose,
  PanelLeftOpen,
  Search,
  X,
} from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";

export interface DashboardNavItem {
  href: string;
  label: string;
  icon: ReactNode;
  active: boolean;
}

export interface DashboardShellProps {
  homeHref?: string;
  navItems: ReadonlyArray<DashboardNavItem>;
  sidebarCollapsed: boolean;
  onToggleSidebar: () => void;
  onOpenSearch: () => void;
  authMode: string | null;
  userDisplayName: string | null;
  userStatus: string | null;
  userLoading: boolean;
  userOffline: boolean;
  workspaceMode?: boolean;
  children: ReactNode;
}

export function DashboardShell({
  homeHref = "/",
  navItems,
  sidebarCollapsed,
  onToggleSidebar,
  onOpenSearch,
  authMode,
  userDisplayName,
  userStatus,
  userLoading,
  userOffline,
  workspaceMode = false,
  children,
}: DashboardShellProps) {
  const [mobileOpen, setMobileOpen] = useState(false);

  useEffect(() => {
    const handleKeyDown = (event: KeyboardEvent) => {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === "k") {
        event.preventDefault();
        onOpenSearch();
      }
    };
    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [onOpenSearch]);

  const navContent = (
    <div className="flex h-full flex-col justify-between p-3">
      <div>
        <div className="mb-4 flex items-center justify-between px-2 py-1.5">
          <Link
            href={homeHref}
            className={cn(
              "text-sm font-bold tracking-widest text-primary",
              sidebarCollapsed && "sr-only",
            )}
          >
            CONTEXTFLOW
          </Link>
          <Button
            variant="ghost"
            size="icon"
            aria-label={
              sidebarCollapsed ? "Mở rộng thanh bên" : "Thu gọn thanh bên"
            }
            onClick={onToggleSidebar}
            className="hidden lg:inline-flex"
          >
            {sidebarCollapsed ? (
              <PanelLeftOpen size={18} />
            ) : (
              <PanelLeftClose size={18} />
            )}
          </Button>
          <Button
            variant="ghost"
            size="icon"
            aria-label="Đóng menu"
            onClick={() => setMobileOpen(false)}
            className="lg:hidden"
          >
            <X size={18} />
          </Button>
        </div>

        <nav className="flex flex-col gap-1" aria-label="Điều hướng chính">
          {navItems.map((item) => (
            <Link
              key={item.href}
              href={item.href}
              onClick={() => setMobileOpen(false)}
              title={sidebarCollapsed ? item.label : undefined}
              className={cn(
                "flex items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-medium transition-colors",
                item.active
                  ? "bg-primary/10 text-primary"
                  : "text-muted-foreground hover:bg-muted hover:text-foreground",
                sidebarCollapsed && "justify-center px-2",
              )}
            >
              <span className="shrink-0">{item.icon}</span>
              {!sidebarCollapsed ? (
                <span className="truncate">{item.label}</span>
              ) : null}
            </Link>
          ))}
        </nav>
      </div>

      <div
        className={cn(
          "border-t border-border pt-3 text-xs text-muted-foreground",
          sidebarCollapsed && "text-center",
        )}
      >
        {!sidebarCollapsed ? (
          <div className="px-2">
            {userLoading
              ? "Đang tải tài khoản..."
              : userDisplayName
                ? userDisplayName
                : userOffline
                  ? "Core API chưa kết nối"
                  : "Chế độ cục bộ"}
          </div>
        ) : null}
      </div>
    </div>
  );

  return (
    <div
      className={cn(
        "flex bg-background text-foreground",
        workspaceMode ? "h-dvh overflow-hidden" : "min-h-screen",
      )}
    >
      {mobileOpen ? (
        <div
          className="fixed inset-0 z-40 bg-slate-900/40 lg:hidden"
          onClick={() => setMobileOpen(false)}
        />
      ) : null}

      <aside
        className={cn(
          "fixed inset-y-0 left-0 z-50 border-r border-border bg-surface transition-all motion-reduce:transition-none lg:static lg:z-auto",
          sidebarCollapsed ? "lg:w-16" : "lg:w-64",
          mobileOpen
            ? "w-64 translate-x-0"
            : "-translate-x-full lg:translate-x-0",
        )}
      >
        {navContent}
      </aside>

      <div
        className={cn(
          "flex min-w-0 flex-1 flex-col",
          workspaceMode && "min-h-0 overflow-hidden",
        )}
      >
        <header
          className={cn(
            "z-30 flex items-center justify-between gap-4 border-b border-border bg-surface/95 px-4 backdrop-blur-xs lg:px-6",
            workspaceMode ? "h-12 shrink-0" : "sticky top-0 h-14",
          )}
        >
          <div className="flex items-center gap-3">
            <Button
              variant="ghost"
              size="icon"
              aria-label="Mở menu điều hướng"
              onClick={() => setMobileOpen(true)}
              className="lg:hidden"
            >
              <Menu size={18} />
            </Button>
            <Button
              variant="outline"
              size="sm"
              onClick={onOpenSearch}
              className="w-52 justify-between text-muted-foreground sm:w-72"
            >
              <span className="flex items-center gap-2">
                <Search size={14} />
                <span>Tìm kiếm dự án...</span>
              </span>
              <kbd className="rounded bg-muted px-1.5 py-0.5 font-mono text-[11px]">
                Ctrl+K
              </kbd>
            </Button>
          </div>

          <div className="flex items-center gap-2.5">
            {authMode ? <Badge variant="warning">{authMode}</Badge> : null}
            {userDisplayName && userStatus ? (
              <div className="flex items-center gap-2 text-sm">
                <span className="hidden font-medium sm:inline">
                  {userDisplayName}
                </span>
                <Badge
                  variant={userStatus === "ACTIVE" ? "success" : "secondary"}
                >
                  {userStatus}
                </Badge>
              </div>
            ) : userOffline ? (
              <Badge variant="secondary">Offline</Badge>
            ) : null}
          </div>
        </header>

        <main
          className={cn(
            "min-w-0 flex-1",
            workspaceMode && "min-h-0 overflow-hidden",
          )}
        >
          {children}
        </main>
      </div>
    </div>
  );
}
