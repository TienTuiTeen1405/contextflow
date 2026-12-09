"use client";

import {
  BookMarked,
  Compass,
  ShieldCheck,
  SplitSquareHorizontal,
  X,
} from "lucide-react";
import {
  Button,
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
} from "@/components/ui";
import { useWorkspaceUi, type RightPanelTab } from "@/store/workspace-ui.store";
import { useKnowledgeItems } from "../hooks/use-knowledge-items";
import { ContextBoxPanel } from "./context-box-panel";
import {
  DualPaneViewer,
  type QuoteInputPayload,
} from "./dual-pane-viewer";
import { KnowledgeBasePanel } from "./knowledge-base-panel";
import { SotPanel, type SotQuickTurnOption } from "./sot-panel";

export interface WorkspaceKnowledgePanelProps {
  userId: string;
  projectId: string;
  conversationId?: string;
  stageTurns?: SotQuickTurnOption[];
  isInSubBranch?: boolean;
  onSelectStage?: (conversationId: string | null, stageId: string) => void;
  onAttachQuote?: (
    quote: QuoteInputPayload,
    target?: "main" | "current",
  ) => void;
  onClose?: () => void;
}

const TAB_TITLES: Record<RightPanelTab, string> = {
  sot: "Source of Truth (SoT)",
  kb: "Knowledge Base",
  "context-box": "Context Box",
  "dual-pane": "Dual-Pane Viewer",
};

export function WorkspaceKnowledgePanel({
  userId,
  projectId,
  conversationId,
  stageTurns = [],
  isInSubBranch = false,
  onSelectStage,
  onAttachQuote,
  onClose,
}: WorkspaceKnowledgePanelProps) {
  const rightPanelTab = useWorkspaceUi((state) => state.rightPanelTab);
  const setRightPanelTab = useWorkspaceUi((state) => state.setRightPanelTab);
  const dualPaneSource = useWorkspaceUi((state) => state.dualPaneSource);

  const { data: kbList } = useKnowledgeItems(userId, projectId);
  const kbQuickOptions = (kbList?.items ?? []).map((item) => ({
    id: item.id,
    title: item.title,
  }));

  return (
    <div className="flex h-full min-h-0 flex-col bg-surface">
      <Tabs
        value={rightPanelTab}
        onValueChange={(next) => setRightPanelTab(next as RightPanelTab)}
        className="flex min-h-0 flex-1 flex-col gap-0"
      >
        <div className="shrink-0 border-b border-border">
          <div className="flex h-12 items-center justify-between gap-2 px-3.5">
            <h2 className="truncate text-sm font-semibold text-foreground">
              {TAB_TITLES[rightPanelTab]}
            </h2>
            {onClose ? (
              <Button
                type="button"
                variant="ghost"
                size="icon"
                aria-label="Đóng bảng tri thức"
                onClick={onClose}
                className="h-8 w-8 shrink-0"
              >
                <X size={16} />
              </Button>
            ) : null}
          </div>

          <div className="border-t border-border/70 px-3 py-2 xl:hidden">
            <TabsList className="grid w-full grid-cols-4">
              <TabsTrigger value="sot" className="px-2 py-1.5 text-xs">
                <span className="inline-flex items-center justify-center gap-1">
                  <ShieldCheck size={13} aria-hidden="true" />
                  <span>SoT</span>
                </span>
              </TabsTrigger>
              <TabsTrigger value="kb" className="px-2 py-1.5 text-xs">
                <span className="inline-flex items-center justify-center gap-1">
                  <BookMarked size={13} aria-hidden="true" />
                  <span>KB</span>
                </span>
              </TabsTrigger>
              <TabsTrigger value="context-box" className="px-2 py-1.5 text-xs">
                <span className="inline-flex items-center justify-center gap-1">
                  <Compass size={13} aria-hidden="true" />
                  <span>Context</span>
                </span>
              </TabsTrigger>
              <TabsTrigger value="dual-pane" className="px-2 py-1.5 text-xs">
                <span className="inline-flex items-center justify-center gap-1">
                  <SplitSquareHorizontal size={13} aria-hidden="true" />
                  <span className="truncate">Dual</span>
                  {dualPaneSource ? (
                    <span
                      aria-hidden="true"
                      className="h-1.5 w-1.5 shrink-0 rounded-full bg-primary"
                    />
                  ) : null}
                </span>
              </TabsTrigger>
            </TabsList>
          </div>
        </div>

        <div className="min-h-0 flex-1 overflow-y-auto p-3.5">
          <TabsContent value="sot">
            <SotPanel
              userId={userId}
              projectId={projectId}
              stageTurns={stageTurns}
              kbItems={kbQuickOptions}
            />
          </TabsContent>

          <TabsContent value="kb">
            <KnowledgeBasePanel userId={userId} projectId={projectId} />
          </TabsContent>

          <TabsContent value="context-box">
            <ContextBoxPanel
              userId={userId}
              projectId={projectId}
              conversationId={conversationId}
              onSelectStage={onSelectStage}
            />
          </TabsContent>

          <TabsContent value="dual-pane">
            <DualPaneViewer
              userId={userId}
              projectId={projectId}
              isInSubBranch={isInSubBranch}
              onAttachQuote={onAttachQuote}
            />
          </TabsContent>
        </div>
      </Tabs>
    </div>
  );
}
