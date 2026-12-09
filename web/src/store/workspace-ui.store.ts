import { create } from "zustand";
import type { components } from "@/lib/api/generated/public";

export type QuoteSourceKind = components["schemas"]["QuoteSourceKind"];
export type RightPanelTab = "context-box" | "sot" | "kb" | "dual-pane";
export const AUTO_COMMIT_SOT_STORAGE_KEY = "contextflow.autoCommitSot";

export interface DualPaneSourceRef {
  sourceKind: QuoteSourceKind;
  sourceId: string;
}

// UI state only. History, permissions and request status belong to Core / TanStack Query.
interface WorkspaceUiState {
  leftPanelOpen: boolean;
  rightPanelOpen: boolean;
  rightPanelTab: RightPanelTab;
  dualPaneOpen: boolean;
  dualPaneSource: DualPaneSourceRef | null;
  commandPaletteOpen: boolean;
  sidebarCollapsed: boolean;
  authMode: string | null;
  autoCommitSot: boolean;
  setLeftPanelOpen: (open: boolean) => void;
  toggleLeftPanel: () => void;
  setRightPanelOpen: (open: boolean) => void;
  setRightPanelTab: (tab: RightPanelTab) => void;
  toggleRightPanelTab: (tab: RightPanelTab) => void;
  setDualPaneOpen: (open: boolean) => void;
  openDualPane: (sourceKind: QuoteSourceKind, sourceId: string) => void;
  closeDualPane: () => void;
  setCommandPaletteOpen: (open: boolean) => void;
  setSidebarCollapsed: (collapsed: boolean) => void;
  toggleSidebar: () => void;
  setAuthMode: (mode: string | null) => void;
  setAutoCommitSot: (enabled: boolean) => void;
  hydrateAutoCommitSot: () => void;
  resetWorkspaceUi: () => void;
}

export const useWorkspaceUi = create<WorkspaceUiState>((set) => ({
  leftPanelOpen: true,
  rightPanelOpen: false,
  rightPanelTab: "context-box",
  dualPaneOpen: false,
  dualPaneSource: null,
  commandPaletteOpen: false,
  sidebarCollapsed: false,
  authMode: null,
  autoCommitSot: false,
  setLeftPanelOpen: (leftPanelOpen) => set({ leftPanelOpen }),
  toggleLeftPanel: () =>
    set((state) => ({ leftPanelOpen: !state.leftPanelOpen })),
  setRightPanelOpen: (rightPanelOpen) => set({ rightPanelOpen }),
  setRightPanelTab: (rightPanelTab) => set({ rightPanelTab }),
  toggleRightPanelTab: (tab) =>
    set((state) =>
      state.rightPanelOpen && state.rightPanelTab === tab
        ? { rightPanelOpen: false }
        : { rightPanelOpen: true, rightPanelTab: tab },
    ),
  setDualPaneOpen: (dualPaneOpen) => set({ dualPaneOpen }),
  openDualPane: (sourceKind, sourceId) =>
    set({
      rightPanelOpen: true,
      dualPaneOpen: true,
      dualPaneSource: { sourceKind, sourceId },
      rightPanelTab: "dual-pane",
    }),
  closeDualPane: () =>
    set((state) => ({
      dualPaneOpen: false,
      dualPaneSource: null,
      rightPanelTab:
        state.rightPanelTab === "dual-pane"
          ? "context-box"
          : state.rightPanelTab,
    })),
  setCommandPaletteOpen: (commandPaletteOpen) => set({ commandPaletteOpen }),
  setSidebarCollapsed: (sidebarCollapsed) => set({ sidebarCollapsed }),
  toggleSidebar: () =>
    set((state) => ({ sidebarCollapsed: !state.sidebarCollapsed })),
  setAuthMode: (authMode) => set({ authMode }),
  setAutoCommitSot: (enabled) => {
    if (typeof window !== "undefined") {
      try {
        window.localStorage.setItem(
          AUTO_COMMIT_SOT_STORAGE_KEY,
          enabled ? "true" : "false",
        );
      } catch {
        // Ignore storage errors in restricted environments.
      }
    }
    set({ autoCommitSot: enabled });
  },
  hydrateAutoCommitSot: () => {
    if (typeof window === "undefined") return;
    try {
      const stored =
        window.localStorage.getItem(AUTO_COMMIT_SOT_STORAGE_KEY) === "true";
      set({ autoCommitSot: stored });
    } catch {
      // Ignore storage errors in restricted environments.
    }
  },
  resetWorkspaceUi: () =>
    set({
      rightPanelOpen: false,
      rightPanelTab: "context-box",
      dualPaneOpen: false,
      dualPaneSource: null,
      commandPaletteOpen: false,
    }),
}));
