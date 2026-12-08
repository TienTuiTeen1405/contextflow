"use client";

import { useState, type ReactNode, type RefObject } from "react";
import { Menu, PanelLeftClose, PanelLeftOpen, Shield, X } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";

export interface AdminNavItem {
  id: string;
  label: string;
  icon: ReactNode;
  active: boolean;
  tag?: string;
  tagVariant?: "default" | "warning" | "muted";
  onSelect: () => void;
}

export interface AdminNavGroup {
  title: string;
  items: ReadonlyArray<AdminNavItem>;
}

export interface AdminShellProps {
  groups: ReadonlyArray<AdminNavGroup>;
  activeTitle: string;
  sidebarCollapsed: boolean;
  onToggleSidebar: () => void;
  authMode: string | null;
  adminDisplayName: string;
  adminEmail: string;
  platformKeyBadge?: string;
  mainRef?: RefObject<HTMLElement | null>;
  children: ReactNode;
}

function initialsFromName(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return "AD";
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase();
}

export function AdminShell({
  groups,
  activeTitle,
  sidebarCollapsed,
  onToggleSidebar,
  authMode,
  adminDisplayName,
  adminEmail,
  platformKeyBadge,
  mainRef,
  children,
}: AdminShellProps) {
  const [mobileOpen, setMobileOpen] = useState(false);

  const railContent = (
    <div className="flex h-full min-h-0 flex-col">
      <div className="shrink-0 px-3 pt-4">
        <div className="mb-3 flex items-center justify-between gap-2 border-b border-slate-800 px-2 pb-4">
          {!sidebarCollapsed ? (
            <div className="min-w-0 space-y-1.5">
              <div className="text-xs font-bold tracking-[0.14em] text-white">
                CONTEXTFLOW
              </div>
              <div className="inline-flex items-center gap-1.5 rounded-full border border-blue-400/40 bg-primary/25 px-2 py-0.5 text-[10px] font-bold tracking-wider text-blue-200">
                <Shield size={11} />
                <span>ADMIN CONSOLE</span>
              </div>
            </div>
          ) : null}

          <button
            type="button"
            aria-label={
              sidebarCollapsed ? "Mở rộng thanh bên" : "Thu gọn thanh bên"
            }
            onClick={onToggleSidebar}
            className="hidden h-8 w-8 shrink-0 cursor-pointer items-center justify-center rounded-lg border border-slate-800 text-slate-400 transition-colors hover:bg-slate-800 hover:text-white lg:inline-flex"
          >
            {sidebarCollapsed ? (
              <PanelLeftOpen size={16} />
            ) : (
              <PanelLeftClose size={16} />
            )}
          </button>

          <button
            type="button"
            aria-label="Đóng menu quản trị"
            onClick={() => setMobileOpen(false)}
            className="inline-flex h-8 w-8 shrink-0 cursor-pointer items-center justify-center rounded-lg border border-slate-800 text-slate-400 transition-colors hover:bg-slate-800 hover:text-white lg:hidden"
          >
            <X size={16} />
          </button>
        </div>
      </div>

      <nav
        className="min-h-0 flex-1 space-y-4 overflow-y-auto px-3 py-2"
        aria-label="Điều hướng Quản trị"
      >
        {groups.map((group) => (
          <div key={group.title} className="space-y-1">
            {!sidebarCollapsed ? (
              <div className="px-2.5 pb-1 text-[10.5px] font-bold uppercase tracking-wider text-slate-400">
                {group.title}
              </div>
            ) : null}

            <div className="flex flex-col gap-1">
              {group.items.map((item) => (
                <button
                  key={item.id}
                  type="button"
                  title={sidebarCollapsed ? item.label : undefined}
                  onClick={() => {
                    item.onSelect();
                    setMobileOpen(false);
                  }}
                  className={cn(
                    "flex w-full cursor-pointer items-center justify-between gap-2 rounded-xl px-2.5 py-2 text-left text-sm transition-colors",
                    item.active
                      ? "bg-primary font-semibold text-white"
                      : "font-medium text-slate-300 hover:bg-slate-800 hover:text-white",
                    sidebarCollapsed && "justify-center px-2",
                  )}
                >
                  <span className="flex min-w-0 items-center gap-2.5">
                    <span className="shrink-0">{item.icon}</span>
                    {!sidebarCollapsed ? (
                      <span className="truncate">{item.label}</span>
                    ) : null}
                  </span>
                  {!sidebarCollapsed && item.tag ? (
                    <span
                      className={cn(
                        "shrink-0 rounded-full px-1.5 py-0.5 text-[10px] font-semibold",
                        item.tagVariant === "warning"
                          ? "bg-amber-500/25 text-amber-200"
                          : item.tagVariant === "muted"
                            ? "bg-slate-700/80 text-slate-300"
                            : "bg-white/15 text-slate-100",
                      )}
                    >
                      {item.tag}
                    </span>
                  ) : null}
                </button>
              ))}
            </div>
          </div>
        ))}
      </nav>

      <div
        className={cn(
          "flex shrink-0 items-center gap-2.5 border-t border-slate-800 bg-slate-950 px-3.5 py-3.5",
          sidebarCollapsed && "justify-center px-2",
        )}
      >
        <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full border border-slate-700 bg-slate-800 text-xs font-bold text-blue-200">
          {initialsFromName(adminDisplayName)}
        </div>
        {!sidebarCollapsed ? (
          <div className="min-w-0">
            <div className="truncate text-xs font-semibold text-white">
              {adminDisplayName}
            </div>
            <div className="truncate font-mono text-[11px] text-slate-400">
              {adminEmail}
            </div>
          </div>
        ) : null}
      </div>
    </div>
  );

  return (
    <div className="flex h-dvh overflow-hidden bg-background text-foreground">
      {mobileOpen ? (
        <div
          className="fixed inset-0 z-40 bg-slate-950/50 lg:hidden"
          onClick={() => setMobileOpen(false)}
        />
      ) : null}

      <aside
        className={cn(
          "fixed inset-y-0 left-0 z-50 h-full shrink-0 border-r border-slate-800 bg-slate-950 text-slate-50 transition-all motion-reduce:transition-none lg:static lg:z-auto",
          sidebarCollapsed ? "lg:w-[72px]" : "lg:w-72",
          mobileOpen
            ? "w-72 translate-x-0"
            : "-translate-x-full lg:translate-x-0",
        )}
      >
        {railContent}
      </aside>

      <div className="flex min-h-0 min-w-0 flex-1 flex-col overflow-hidden">
        <header className="z-30 flex h-14 shrink-0 items-center justify-between gap-4 border-b border-border bg-surface/95 px-4 backdrop-blur-xs lg:px-6">
          <div className="flex min-w-0 items-center gap-3">
            <Button
              variant="ghost"
              size="icon"
              aria-label="Mở menu quản trị"
              onClick={() => setMobileOpen(true)}
              className="lg:hidden"
            >
              <Menu size={18} />
            </Button>
            <div className="flex min-w-0 items-center gap-2 text-sm text-muted-foreground">
              <span className="hidden sm:inline">Admin Console</span>
              <span className="hidden sm:inline">/</span>
              <strong className="truncate font-semibold text-foreground">
                {activeTitle}
              </strong>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {authMode ? <Badge variant="warning">{authMode}</Badge> : null}
            <Badge variant="success">ROLE: ADMIN</Badge>
            {platformKeyBadge ? (
              <Badge
                variant="outline"
                className="hidden font-mono sm:inline-flex"
              >
                {platformKeyBadge}
              </Badge>
            ) : null}
          </div>
        </header>

        <main ref={mainRef} className="min-h-0 flex-1 overflow-y-auto">
          <div className="mx-auto w-full max-w-6xl px-4 py-6 lg:px-6">
            {children}
          </div>
        </main>
      </div>
    </div>
  );
}
