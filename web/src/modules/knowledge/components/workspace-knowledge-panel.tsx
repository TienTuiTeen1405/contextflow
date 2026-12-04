"use client";

import {
  BookMarked,
  Compass,
  ShieldCheck,
  SplitSquareHorizontal,
} from "lucide-react";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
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
  onSelectStage?: (conversationId: string | null, stageId: string) => void;
  onAttachQuote?: (quote: QuoteInputPayload) => void;
}

export function WorkspaceKnowledgePanel({
  userId,
  projectId,
  conversationId,
  stageTurns = [],
  onSelectStage,
  onAttachQuote,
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
    <Card className="h-full">
      <CardHeader className="pb-3">
        <CardTitle className="text-base">Tri thức &amp; Điều hướng</CardTitle>
        <CardDescription>
          Context Box, Source of Truth (SoT), Knowledge Base &amp; Dual-Pane.
        </CardDescription>
      </CardHeader>
      <CardContent>
        <Tabs
          value={rightPanelTab}
          onValueChange={(next) => setRightPanelTab(next as RightPanelTab)}
        >
          <TabsList className="flex w-full flex-wrap">
            <TabsTrigger value="sot" className="flex-1 text-xs">
              <span className="inline-flex items-center gap-1">
                <ShieldCheck size={13} />
                SoT
              </span>
            </TabsTrigger>
            <TabsTrigger value="kb" className="flex-1 text-xs">
              <span className="inline-flex items-center gap-1">
                <BookMarked size={13} />
                KB
              </span>
            </TabsTrigger>
            <TabsTrigger value="context-box" className="flex-1 text-xs">
              <span className="inline-flex items-center gap-1">
                <Compass size={13} />
                Context Box
              </span>
            </TabsTrigger>
            <TabsTrigger value="dual-pane" className="flex-1 text-xs">
              <span className="inline-flex items-center gap-1">
                <SplitSquareHorizontal size={13} />
                Dual-Pane{dualPaneSource ? " •" : ""}
              </span>
            </TabsTrigger>
          </TabsList>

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
              onAttachQuote={onAttachQuote}
            />
          </TabsContent>
        </Tabs>
      </CardContent>
    </Card>
  );
}
