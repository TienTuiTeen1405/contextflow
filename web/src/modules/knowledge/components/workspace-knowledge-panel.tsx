"use client";

import { BookMarked, Compass, ShieldCheck, SplitSquareHorizontal } from "lucide-react";
import { EmptyState } from "@/components/feedback";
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
import { KnowledgeBasePanel } from "./knowledge-base-panel";
import { SotPanel, type SotQuickTurnOption } from "./sot-panel";

export interface WorkspaceKnowledgePanelProps {
  userId: string;
  projectId: string;
  conversationId?: string;
  stageTurns?: SotQuickTurnOption[];
  onSelectStage?: (conversationId: string | null, stageId: string) => void;
}

export function WorkspaceKnowledgePanel({
  userId,
  projectId,
  stageTurns = [],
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
            <EmptyState
              icon={<Compass size={20} />}
              title="Context Box (Commit 3)"
              description="Điều hướng nhanh các Stage, Chapter, Turn đã lưu trong dự án."
            />
          </TabsContent>

          <TabsContent value="dual-pane">
            <EmptyState
              icon={<SplitSquareHorizontal size={20} />}
              title="Dual-Pane Viewer (Commit 3)"
              description="Xem nguồn nguyên bản, xử lý tombstone 410 và trích dẫn Dual-Anchor."
            />
          </TabsContent>
        </Tabs>
      </CardContent>
    </Card>
  );
}
