"use client";

import { useState } from "react";
import { Compass, ExternalLink } from "lucide-react";
import { AlertBanner, EmptyState, Skeleton } from "@/components/feedback";
import { Badge, Button, Switch } from "@/components/ui";
import { getApiErrorMessage } from "@/lib/api/client";
import { useWorkspaceUi } from "@/store/workspace-ui.store";
import { useContextBoxItems } from "../hooks/use-navigation";

export interface ContextBoxPanelProps {
  userId: string;
  projectId: string;
  conversationId?: string;
  onSelectStage?: (conversationId: string | null, stageId: string) => void;
}

export function ContextBoxPanel({
  userId,
  projectId,
  conversationId,
  onSelectStage,
}: ContextBoxPanelProps) {
  const openDualPane = useWorkspaceUi((state) => state.openDualPane);
  const [onlyCurrentConversation, setOnlyCurrentConversation] = useState(true);

  const filterConvId = onlyCurrentConversation ? conversationId : undefined;
  const {
    data: contextBox,
    isLoading,
    error,
  } = useContextBoxItems(userId, projectId, filterConvId);

  const items = contextBox?.items ?? [];

  return (
    <div className="space-y-3">
      {conversationId ? (
        <label className="flex items-center justify-between gap-2 rounded-xl border border-border bg-muted/20 px-3 py-2 text-xs">
          <span className="text-muted-foreground">
            Chỉ lọc theo hội thoại hiện tại
          </span>
          <Switch
            checked={onlyCurrentConversation}
            onCheckedChange={setOnlyCurrentConversation}
          />
        </label>
      ) : null}

      {isLoading ? (
        <div className="space-y-2">
          <Skeleton className="h-20 w-full rounded-xl" />
          <Skeleton className="h-20 w-full rounded-xl" />
        </div>
      ) : error ? (
        <AlertBanner
          variant="destructive"
          title="Không thể tải Context Box"
          description={getApiErrorMessage(error)}
        />
      ) : items.length === 0 ? (
        <EmptyState
          icon={<Compass size={20} />}
          title="Context Box chưa có mục nào"
          description="Các Stage, Chapter và Turn tham chiếu sẽ xuất hiện tại đây để bạn nhảy nhanh."
        />
      ) : (
        <div className="space-y-2.5">
          {items.map((item) => (
            <div
              key={item.id}
              className="space-y-2 rounded-xl border border-border bg-surface p-3 text-xs"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex flex-wrap items-center gap-1.5">
                  <Badge variant="outline">{item.targetKind}</Badge>
                  <Badge
                    variant={
                      item.linkStatus === "AVAILABLE" ? "success" : "warning"
                    }
                  >
                    {item.linkStatus}
                  </Badge>
                </div>
                <span className="font-mono text-[10px] text-muted-foreground">
                  {item.targetId.slice(0, 8)}
                </span>
              </div>

              {item.summarySnippet ? (
                <p className="whitespace-pre-wrap leading-relaxed text-foreground">
                  {item.summarySnippet}
                </p>
              ) : null}

              {item.linkStatus === "UNAVAILABLE" && item.tombstoneLabel ? (
                <p className="text-[11px] text-amber-700">
                  Đã xóa: {item.tombstoneLabel}
                </p>
              ) : null}

              <div className="flex flex-wrap items-center justify-between gap-2 border-t border-border pt-2">
                <span className="text-[11px] text-muted-foreground">
                  {new Date(item.updatedAt).toLocaleString("vi-VN")}
                </span>
                <div className="flex items-center gap-1.5">
                  {item.targetKind === "TURN" ? (
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      onClick={() => openDualPane("MAIN_TURN", item.targetId)}
                    >
                      <ExternalLink size={12} />
                      Dual-Pane
                    </Button>
                  ) : null}
                  {item.targetKind === "MAIN_STAGE" && onSelectStage ? (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={() =>
                        onSelectStage(item.conversationId ?? null, item.targetId)
                      }
                    >
                      Mở Stage
                    </Button>
                  ) : null}
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
