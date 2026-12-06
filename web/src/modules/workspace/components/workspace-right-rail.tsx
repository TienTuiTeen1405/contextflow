"use client";

import type { ReactNode } from "react";
import {
  BookMarked,
  Compass,
  ShieldCheck,
  SplitSquareHorizontal,
} from "lucide-react";
import { cn } from "@/lib/utils";
import type { RightPanelTab } from "@/store/workspace-ui.store";

export interface WorkspaceRightRailProps {
  activeTab: RightPanelTab;
  isOpen: boolean;
  hasDualPaneSource: boolean;
  onToggleTab: (tab: RightPanelTab) => void;
}

const RAIL_ITEMS: ReadonlyArray<{
  tab: RightPanelTab;
  label: string;
  title: string;
  icon: ReactNode;
}> = [
  {
    tab: "sot",
    label: "SoT",
    title: "Source of Truth (SoT)",
    icon: <ShieldCheck size={17} aria-hidden="true" />,
  },
  {
    tab: "kb",
    label: "KB",
    title: "Knowledge Base",
    icon: <BookMarked size={17} aria-hidden="true" />,
  },
  {
    tab: "context-box",
    label: "Context",
    title: "Context Box",
    icon: <Compass size={17} aria-hidden="true" />,
  },
  {
    tab: "dual-pane",
    label: "Dual",
    title: "Dual-Pane Viewer",
    icon: <SplitSquareHorizontal size={17} aria-hidden="true" />,
  },
];

export function WorkspaceRightRail({
  activeTab,
  isOpen,
  hasDualPaneSource,
  onToggleTab,
}: WorkspaceRightRailProps) {
  return (
    <aside
      aria-label="Thanh công cụ tri thức"
      className="hidden w-[54px] shrink-0 flex-col items-center gap-1.5 border-l border-border bg-background/80 px-1 py-2.5 sm:flex"
    >
      {RAIL_ITEMS.map((item) => {
        const isActive = isOpen && activeTab === item.tab;
        return (
          <button
            key={item.tab}
            type="button"
            title={item.title}
            aria-label={item.title}
            aria-pressed={isActive}
            onClick={() => onToggleTab(item.tab)}
            className={cn(
              "relative flex w-[44px] cursor-pointer flex-col items-center justify-center gap-1 rounded-xl border px-0.5 py-2 transition-colors",
              isActive
                ? "border-primary/25 bg-surface text-primary shadow-xs"
                : "border-transparent text-muted-foreground hover:bg-surface hover:text-foreground",
            )}
          >
            {item.tab === "dual-pane" && hasDualPaneSource ? (
              <span
                aria-hidden="true"
                className="absolute top-1.5 right-1.5 h-1.5 w-1.5 rounded-full bg-primary"
              />
            ) : null}
            {item.icon}
            <span className="text-[10px] font-semibold leading-none tracking-tight">
              {item.label}
            </span>
            {isActive ? (
              <span
                aria-hidden="true"
                className="absolute -right-1 top-2 bottom-2 w-[3px] rounded-l bg-primary"
              />
            ) : null}
          </button>
        );
      })}
    </aside>
  );
}
