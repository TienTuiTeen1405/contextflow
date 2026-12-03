import { create } from "zustand";
import type { components } from "@/lib/api/generated/public";

export type QuoteSourceKind = components["schemas"]["QuoteSourceKind"];
export type RightPanelTab = "context-box" | "sot" | "kb" | "dual-pane";

export interface DualPaneSourceRef {
  sourceKind: QuoteSourceKind;
  sourceId: string;
}

// UI state only. History, permissions and request status belong to Core / TanStack Query.
interface WorkspaceUiState {
  rightPanelTab: RightPanelTab;
  dualPaneOpen: boolean;
  dualPaneSource: DualPaneSourceRef | null;
  commandPaletteOpen: boolean;
  sidebarCollapsed: boolean;
  authMode: string | null;
  setRightPanelTab: (tab: RightPanelTab) => void;
  setDualPaneOpen: (open: boolean) => void;
  openDualPane: (sourceKind: QuoteSourceKind, sourceId: string) => void;
  closeDualPane: () => void;
  setCommandPaletteOpen: (open: boolean) => void;
  toggleSidebar: () => void;
  setAuthMode: (mode: string | null) => void;
  resetWorkspaceUi: () => void;
}

export const useWorkspaceUi = create<WorkspaceUiState>((set) => ({
  rightPanelTab: "context-box",
  dualPaneOpen: false,
  dualPaneSource: null,
  commandPaletteOpen: false,
  sidebarCollapsed: false,
  authMode: null,
  setRightPanelTab: (rightPanelTab) => set({ rightPanelTab }),
  setDualPaneOpen: (dualPaneOpen) => set({ dualPaneOpen }),
  openDualPane: (sourceKind, sourceId) =>
    set({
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
  toggleSidebar: () =>
    set((state) => ({ sidebarCollapsed: !state.sidebarCollapsed })),
  setAuthMode: (authMode) => set({ authMode }),
  resetWorkspaceUi: () =>
    set({
      rightPanelTab: "context-box",
      dualPaneOpen: false,
      dualPaneSource: null,
      commandPaletteOpen: false,
    }),
}));
