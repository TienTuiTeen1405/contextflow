"use client";

import { AtSign, Bot, MessageSquareText, Quote, User } from "lucide-react";
import { AlertBanner, EmptyState, Skeleton } from "@/components/feedback";
import { Badge } from "@/components/ui";
import { getApiErrorMessage } from "@/lib/api/client";
import type { MainReference, QuoteSaved, Turn } from "../api/chat.api";
import { useContextIndicator, useStageTurns } from "../hooks/use-stage-turns";
import { ContextIndicatorBar } from "./context-indicator-bar";

export interface StageChatPanelProps {
  userId: string;
  projectId: string;
  conversationId: string;
  stageId: string;
  stageStatus: string;
}

function formatMainReferenceLabel(ref: MainReference): string {
  if (ref.granularity === "STAGE") {
    return `@Main Stage (${ref.targetStageId.slice(0, 8)})`;
  }
  if (ref.granularity === "CHAPTER") {
    return `@Main Chapter (${ref.targetChapterId.slice(0, 8)})`;
  }
  return `@Main Turn (${ref.targetTurnId.slice(0, 8)})`;
}

function TurnItem({ turn }: { turn: Turn }) {
  const quoteMap = new Map<string, QuoteSaved>(
    turn.quotes.map((quote) => [quote.quoteRefId, quote]),
  );

  return (
    <div className="space-y-3 rounded-2xl border border-border bg-surface p-4">
      <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-muted-foreground">
        <div className="flex items-center gap-2">
          <Badge variant="outline" className="font-mono">
            Turn #{turn.sequenceNo}
          </Badge>
          <span className="font-mono text-[11px]">
            rev.{turn.sourceRevision}
          </span>
        </div>
        <span>{new Date(turn.createdAt).toLocaleString("vi-VN")}</span>
      </div>

      {/* User message */}
      <div className="rounded-xl border border-primary/20 bg-primary/5 p-3">
        <div className="mb-1.5 flex items-center gap-1.5 text-xs font-semibold text-primary">
          <User size={13} />
          Bạn
        </div>

        <div className="space-y-2 text-sm text-foreground">
          {turn.userContentBlocks.map((block, idx) => {
            if (block.type === "TEXT") {
              return (
                <p key={idx} className="whitespace-pre-wrap leading-relaxed">
                  {block.text}
                </p>
              );
            }
            const quote = quoteMap.get(block.quoteRefId);
            const preview = quote
              ? quote.snapshotText.length > 180
                ? `${quote.snapshotText.slice(0, 180)}...`
                : quote.snapshotText
              : `Quote ${block.quoteRefId}`;
            return (
              <div
                key={idx}
                className="space-y-1 rounded-lg border border-border bg-surface p-2.5 text-xs"
              >
                <div className="flex flex-wrap items-center justify-between gap-1.5">
                  <span className="inline-flex items-center gap-1 font-medium text-foreground">
                    <Quote size={12} className="text-primary" />
                    Trích dẫn ({quote?.sourceKind ?? "QUOTE_REF"})
                  </span>
                  {quote ? (
                    <Badge
                      variant={
                        quote.linkStatus === "AVAILABLE"
                          ? "success"
                          : "secondary"
                      }
                    >
                      {quote.linkStatus}
                    </Badge>
                  ) : null}
                </div>
                <p className="whitespace-pre-wrap text-muted-foreground">
                  {preview}
                </p>
              </div>
            );
          })}
        </div>

        {turn.mainReferences.length > 0 ? (
          <div className="mt-2 flex flex-wrap gap-1.5">
            {turn.mainReferences.map((ref, idx) => (
              <Badge
                key={idx}
                variant="outline"
                className="font-mono text-[11px]"
              >
                <AtSign size={11} />
                {formatMainReferenceLabel(ref)}
              </Badge>
            ))}
          </div>
        ) : null}
      </div>

      {/* Assistant message */}
      <div className="rounded-xl border border-border bg-muted/20 p-3">
        <div className="mb-1.5 flex items-center gap-1.5 text-xs font-semibold text-foreground">
          <Bot size={13} className="text-primary" />
          ContextFlow AI
        </div>
        <div className="whitespace-pre-wrap text-sm leading-relaxed text-foreground">
          {turn.assistantText}
        </div>
      </div>
    </div>
  );
}

export function StageChatPanel({
  userId,
  projectId,
  conversationId,
  stageId,
  stageStatus,
}: StageChatPanelProps) {
  const {
    data: turnsPage,
    isLoading: turnsLoading,
    error: turnsError,
  } = useStageTurns(userId, projectId, stageId, { limit: 50 });

  const {
    data: indicator,
    isLoading: indicatorLoading,
    error: indicatorError,
  } = useContextIndicator(userId, projectId, conversationId, stageId);

  const turns = turnsPage?.items ?? [];

  return (
    <div className="space-y-4">
      <ContextIndicatorBar
        indicator={indicator}
        isLoading={indicatorLoading}
        error={indicatorError}
      />

      {stageStatus !== "ACTIVE" ? (
        <AlertBanner
          variant="warning"
          title="Stage hiện đang ở chế độ chỉ đọc"
          description={`Trạng thái stage: ${stageStatus}. Không thể gửi thêm tin nhắn mới trên stage này.`}
        />
      ) : null}

      {turnsLoading ? (
        <div className="space-y-3">
          <Skeleton className="h-32 w-full rounded-2xl" />
          <Skeleton className="h-32 w-full rounded-2xl" />
        </div>
      ) : turnsError ? (
        <AlertBanner
          variant="destructive"
          title="Không thể tải lịch sử hội thoại"
          description={getApiErrorMessage(turnsError)}
        />
      ) : turns.length === 0 ? (
        <EmptyState
          icon={<MessageSquareText size={22} />}
          title="Chưa có lượt trao đổi nào"
          description="Main Stage đã sẵn sàng. Lịch sử các turn đã commit sẽ hiển thị tại đây."
        />
      ) : (
        <div className="space-y-3">
          {turnsPage?.hasMore ? (
            <p className="text-center text-xs text-muted-foreground">
              Đang hiển thị {turns.length} lượt trao đổi gần nhất theo thứ tự
              tăng dần.
            </p>
          ) : null}
          {turns.map((turn) => (
            <TurnItem key={turn.id} turn={turn} />
          ))}
        </div>
      )}
    </div>
  );
}
