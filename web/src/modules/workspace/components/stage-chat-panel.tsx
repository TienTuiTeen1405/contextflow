"use client";

import { useState, type FormEvent, type KeyboardEvent } from "react";
import {
  AtSign,
  BookPlus,
  Bot,
  MessageSquareText,
  Quote,
  RefreshCw,
  Send,
  SplitSquareHorizontal,
  Square,
  User,
  X,
} from "lucide-react";
import { AlertBanner, EmptyState, Skeleton } from "@/components/feedback";
import { Badge, Button, Textarea } from "@/components/ui";
import { getApiErrorMessage } from "@/lib/api/client";
import { PrivacyDisclosureModal } from "@/modules/account";
import {
  PromoteQuoteDialog,
  type PromoteQuoteTarget,
} from "@/modules/knowledge";
import {
  useWorkspaceUi,
  type QuoteSourceKind,
} from "@/store/workspace-ui.store";
import type {
  MainReference,
  QuoteInput,
  QuoteSaved,
  Turn,
} from "../api/chat.api";
import { useChatStream } from "../hooks/use-chat-stream";
import { useContextIndicator, useStageTurns } from "../hooks/use-stage-turns";
import { ContextIndicatorBar } from "./context-indicator-bar";
import {
  isSameMainReference,
  MainReferencePicker,
  type SelectedMainRefItem,
} from "./main-reference-picker";

export interface StageChatPanelProps {
  userId: string;
  projectId: string;
  conversationId: string;
  stageId: string;
  stageStatus: string;
  pendingQuotes?: QuoteInput[];
  onRemovePendingQuote?: (quoteRefId: string) => void;
  onClearPendingQuotes?: () => void;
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

function TurnItem({
  turn,
  onOpenDualPane,
  onPromoteQuote,
}: {
  turn: Turn;
  onOpenDualPane: (sourceKind: QuoteSourceKind, sourceId: string) => void;
  onPromoteQuote: (quote: PromoteQuoteTarget) => void;
}) {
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
        <div className="flex items-center gap-2">
          <span>{new Date(turn.createdAt).toLocaleString("vi-VN")}</span>
          <Button
            type="button"
            variant="ghost"
            size="sm"
            onClick={() => onOpenDualPane("MAIN_TURN", turn.id)}
          >
            <SplitSquareHorizontal size={12} />
            Xem Dual-Pane
          </Button>
        </div>
      </div>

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
                {quote ? (
                  <div className="flex flex-wrap items-center gap-1.5 pt-1">
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      onClick={() =>
                        onOpenDualPane(quote.sourceKind, quote.sourceId)
                      }
                    >
                      <SplitSquareHorizontal size={12} />
                      Xem nguồn
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      onClick={() =>
                        onPromoteQuote({
                          quoteRefId: quote.quoteRefId,
                          snapshotText: quote.snapshotText,
                          sourceKind: quote.sourceKind,
                        })
                      }
                    >
                      <BookPlus size={12} />
                      Lưu vào KB
                    </Button>
                  </div>
                ) : null}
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
  pendingQuotes = [],
  onRemovePendingQuote,
  onClearPendingQuotes,
}: StageChatPanelProps) {
  const [draftText, setDraftText] = useState("");
  const [mainPickerOpen, setMainPickerOpen] = useState(false);
  const [pendingMainRefs, setPendingMainRefs] = useState<SelectedMainRefItem[]>(
    [],
  );
  const [promoteTarget, setPromoteTarget] =
    useState<PromoteQuoteTarget | null>(null);
  const openDualPane = useWorkspaceUi((state) => state.openDualPane);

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

  const {
    state: streamState,
    isAcknowledgingDisclosure,
    credentialDeclaredTier,
    sendMessage,
    cancelActiveRequest,
    reconnectStream,
    syncActiveRequestStatus,
    retryLastSend,
    setDisclosureModalOpen,
    confirmDisclosureAndRetry,
  } = useChatStream({
    userId,
    projectId,
    conversationId,
    stageId,
  });

  const turns = turnsPage?.items ?? [];
  const isBusy =
    streamState.status === "submitting" ||
    streamState.status === "streaming" ||
    streamState.status === "cancelling";
  const isStageActive = stageStatus === "ACTIVE";
  const completedTurnAlreadyInHistory = Boolean(
    streamState.completedMeta?.turnId &&
      turns.some((turn) => turn.id === streamState.completedMeta?.turnId),
  );
  const showPendingBubble =
    streamState.status !== "idle" &&
    Boolean(streamState.pendingUserText) &&
    !(streamState.status === "completed" && completedTurnAlreadyInHistory);

  const clearComposerAttachments = () => {
    setDraftText("");
    setPendingMainRefs([]);
    onClearPendingQuotes?.();
  };

  const toggleMainRef = (ref: MainReference, label: string) => {
    setPendingMainRefs((prev) => {
      const exists = prev.some((item) => isSameMainReference(item.ref, ref));
      if (exists) {
        return prev.filter((item) => !isSameMainReference(item.ref, ref));
      }
      return [...prev, { ref, label }];
    });
  };

  const submitCurrentDraft = async () => {
    const trimmed = draftText.trim();
    if (!trimmed || isBusy || !isStageActive) return;
    const accepted = await sendMessage({
      text: trimmed,
      quotes: pendingQuotes,
      mainReferences: pendingMainRefs.map((item) => item.ref),
    });
    if (accepted) {
      clearComposerAttachments();
    }
  };

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    void submitCurrentDraft();
  };

  const handleKeyDown = (event: KeyboardEvent<HTMLTextAreaElement>) => {
    if ((event.ctrlKey || event.metaKey) && event.key === "Enter") {
      event.preventDefault();
      void submitCurrentDraft();
    }
  };

  return (
    <div className="space-y-4">
      <ContextIndicatorBar
        indicator={indicator}
        isLoading={indicatorLoading}
        error={indicatorError}
      />

      {!isStageActive ? (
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
      ) : turns.length === 0 && !showPendingBubble ? (
        <EmptyState
          icon={<MessageSquareText size={22} />}
          title="Chưa có lượt trao đổi nào"
          description="Nhập câu hỏi bên dưới để bắt đầu trao đổi với ContextFlow AI trên Main Stage."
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
            <TurnItem
              key={turn.id}
              turn={turn}
              onOpenDualPane={openDualPane}
              onPromoteQuote={setPromoteTarget}
            />
          ))}
        </div>
      )}

      {streamState.degradedEvent ? (
        <AlertBanner
          variant="warning"
          title={`Truy xuất ngữ cảnh bị suy giảm (${streamState.degradedEvent.overallStatus})`}
          description={
            <div className="space-y-2">
              <p>{streamState.degradedEvent.userMessage}</p>
              <div className="flex flex-wrap gap-1.5">
                {streamState.degradedEvent.components.map((comp, idx) => (
                  <Badge
                    key={`${comp.component}-${idx}`}
                    variant={
                      comp.status === "UNAVAILABLE" ? "destructive" : "warning"
                    }
                    className="font-mono text-[11px]"
                  >
                    {comp.component}: {comp.status}
                  </Badge>
                ))}
              </div>
            </div>
          }
        />
      ) : null}

      {streamState.startedMeta?.mixedTierWarning ||
      streamState.startedMeta?.rolloverSuggested ? (
        <AlertBanner
          variant="warning"
          title="Lưu ý phiên làm việc"
          description={[
            streamState.startedMeta.mixedTierWarning
              ? `Mixed-Tier: tác vụ nền (${streamState.startedMeta.platformTasksInUnpaidTier.join(", ") || "platform"}) chạy trên tier không trả phí.`
              : null,
            streamState.startedMeta.rolloverSuggested
              ? "Ngữ cảnh đã gần ngưỡng soft cap — nên cân nhắc Rollover sang Stage mới (Mốc 2)."
              : null,
          ]
            .filter(Boolean)
            .join(" ")}
        />
      ) : null}

      {showPendingBubble ? (
        <div className="space-y-3 rounded-2xl border border-primary/30 bg-surface p-4">
          <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
            <Badge variant={isBusy ? "default" : "secondary"}>
              {streamState.status === "submitting"
                ? "Đang gửi yêu cầu..."
                : streamState.status === "streaming"
                  ? "AI đang trả lời (SSE)..."
                  : streamState.status === "cancelling"
                    ? "Đang hủy yêu cầu..."
                    : streamState.status === "completed"
                      ? "Đã hoàn tất"
                      : streamState.status === "cancelled"
                        ? `Đã hủy (${streamState.cancelReason ?? "CANCELLED"})`
                        : "Gặp lỗi"}
            </Badge>
            <div className="flex items-center gap-2">
              {streamState.startedMeta ? (
                <span className="font-mono text-[11px] text-muted-foreground">
                  ~
                  {streamState.startedMeta.estimatedInputTokens.toLocaleString(
                    "vi-VN",
                  )}{" "}
                  input tokens · {streamState.startedMeta.effectivePrivacyTier}
                </span>
              ) : null}
              {streamState.status === "streaming" && streamState.requestId ? (
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => void cancelActiveRequest()}
                >
                  <Square size={12} />
                  Dừng
                </Button>
              ) : null}
            </div>
          </div>

          <div className="rounded-xl border border-primary/20 bg-primary/5 p-3">
            <div className="mb-1.5 flex items-center gap-1.5 text-xs font-semibold text-primary">
              <User size={13} />
              Bạn
            </div>
            <p className="whitespace-pre-wrap text-sm leading-relaxed text-foreground">
              {streamState.pendingUserText}
            </p>
          </div>

          <div className="rounded-xl border border-border bg-muted/20 p-3">
            <div className="mb-1.5 flex items-center justify-between gap-2 text-xs font-semibold text-foreground">
              <span className="inline-flex items-center gap-1.5">
                <Bot size={13} className="text-primary" />
                ContextFlow AI
              </span>
              {isBusy ? (
                <span className="inline-block h-2 w-2 animate-pulse rounded-full bg-primary" />
              ) : null}
            </div>
            <div className="whitespace-pre-wrap text-sm leading-relaxed text-foreground">
              {streamState.streamingText || (
                <span className="text-muted-foreground">
                  {streamState.status === "cancelled"
                    ? "Yêu cầu đã được hủy trước khi tạo phản hồi hoàn chỉnh."
                    : "Đang chờ phản hồi từ mô hình..."}
                </span>
              )}
            </div>
          </div>
        </div>
      ) : null}

      {streamState.completedMeta ? (
        <div className="flex flex-wrap items-center gap-2 rounded-xl border border-border bg-muted/20 px-3 py-2 text-xs text-muted-foreground">
          <Badge variant="outline">{streamState.completedMeta.modelUsed}</Badge>
          <Badge variant="secondary">
            Tier: {streamState.completedMeta.effectivePrivacyTier}
          </Badge>
          <Badge
            variant={
              streamState.completedMeta.usageStatus === "AVAILABLE"
                ? "success"
                : streamState.completedMeta.usageStatus === "PARTIAL"
                  ? "warning"
                  : "secondary"
            }
          >
            Usage: {streamState.completedMeta.usageStatus}
          </Badge>
          {streamState.completedMeta.usage.totalTokens !== null ? (
            <span className="font-mono">
              {streamState.completedMeta.usage.totalTokens.toLocaleString(
                "vi-VN",
              )}{" "}
              tokens
            </span>
          ) : null}
        </div>
      ) : null}

      {streamState.syncNotice ? (
        <AlertBanner
          variant="warning"
          title="Đang chờ đồng bộ từ máy chủ"
          description={streamState.syncNotice}
          action={
            streamState.requestId ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={syncActiveRequestStatus}
              >
                <RefreshCw size={13} />
                Đồng bộ trạng thái
              </Button>
            ) : null
          }
        />
      ) : null}

      {streamState.errorMessage ? (
        <AlertBanner
          variant="destructive"
          title="Không thể hoàn tất yêu cầu chat"
          description={
            streamState.retryAfterSeconds
              ? `${streamState.errorMessage} (Thử lại sau ${streamState.retryAfterSeconds}s)`
              : streamState.errorMessage
          }
          action={
            streamState.recoveryAction === "reconnect" ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={reconnectStream}
              >
                <RefreshCw size={13} />
                Kết nối lại luồng
              </Button>
            ) : streamState.recoveryAction === "sync" ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={syncActiveRequestStatus}
              >
                <RefreshCw size={13} />
                Đồng bộ trạng thái
              </Button>
            ) : streamState.recoveryAction === "retry_send" ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => {
                  void retryLastSend().then((ok) => {
                    if (ok) clearComposerAttachments();
                  });
                }}
              >
                <RefreshCw size={13} />
                Thử lại
              </Button>
            ) : null
          }
        />
      ) : null}

      <form
        onSubmit={handleSubmit}
        className="space-y-2.5 rounded-2xl border border-border bg-surface p-3"
      >
        {pendingQuotes.length > 0 || pendingMainRefs.length > 0 ? (
          <div className="space-y-1.5 rounded-xl border border-border bg-muted/20 p-2.5 text-xs">
            {pendingQuotes.length > 0 ? (
              <div className="flex flex-wrap gap-1.5">
                {pendingQuotes.map((quote) => (
                  <span
                    key={quote.quoteRefId}
                    className="inline-flex max-w-full items-center gap-1.5 rounded-full border border-primary/30 bg-primary/5 px-2.5 py-0.5 text-foreground"
                  >
                    <Quote size={11} className="shrink-0 text-primary" />
                    <span className="font-mono text-[10px] text-muted-foreground">
                      {quote.sourceKind} [{quote.locator.charStart}..
                      {quote.locator.charEnd}]
                    </span>
                    <span className="max-w-44 truncate">
                      {quote.snapshotText}
                    </span>
                    {onRemovePendingQuote ? (
                      <button
                        type="button"
                        aria-label="Gỡ trích dẫn"
                        onClick={() => onRemovePendingQuote(quote.quoteRefId)}
                        className="cursor-pointer rounded-full p-0.5 text-muted-foreground hover:text-foreground"
                      >
                        <X size={11} />
                      </button>
                    ) : null}
                  </span>
                ))}
              </div>
            ) : null}

            {pendingMainRefs.length > 0 ? (
              <div className="flex flex-wrap gap-1.5">
                {pendingMainRefs.map((item, idx) => (
                  <span
                    key={`${item.ref.granularity}-${idx}`}
                    className="inline-flex items-center gap-1.5 rounded-full border border-border bg-surface px-2.5 py-0.5 text-foreground"
                  >
                    <AtSign size={11} className="text-primary" />
                    <span className="font-mono text-[10px] text-muted-foreground">
                      {item.ref.granularity}
                    </span>
                    <span className="max-w-48 truncate">{item.label}</span>
                    <button
                      type="button"
                      aria-label="Gỡ tham chiếu @Main"
                      onClick={() => toggleMainRef(item.ref, item.label)}
                      className="cursor-pointer rounded-full p-0.5 text-muted-foreground hover:text-foreground"
                    >
                      <X size={11} />
                    </button>
                  </span>
                ))}
              </div>
            ) : null}
          </div>
        ) : null}

        <Textarea
          value={draftText}
          onChange={(event) => setDraftText(event.target.value)}
          onKeyDown={handleKeyDown}
          rows={3}
          placeholder={
            isStageActive
              ? "Nhập câu hỏi cho Main Stage... (Ctrl/Cmd + Enter để gửi)"
              : "Stage không ở trạng thái ACTIVE."
          }
          disabled={!isStageActive || isBusy}
        />
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex flex-wrap items-center gap-2">
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={!isStageActive || isBusy}
              onClick={() => setMainPickerOpen(true)}
            >
              <AtSign size={13} />
              @Main ({pendingMainRefs.length})
            </Button>
            <span className="text-xs text-muted-foreground">
              <kbd className="rounded border px-1 font-mono">Ctrl</kbd>+
              <kbd className="rounded border px-1 font-mono">Enter</kbd> để gửi.
            </span>
          </div>
          <div className="flex items-center gap-2">
            {isBusy && streamState.requestId ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={streamState.status === "cancelling"}
                onClick={() => void cancelActiveRequest()}
              >
                <Square size={13} />
                {streamState.status === "cancelling"
                  ? "Đang hủy..."
                  : "Dừng trả lời"}
              </Button>
            ) : null}
            <Button
              type="submit"
              size="sm"
              disabled={!isStageActive || isBusy || !draftText.trim()}
            >
              <Send size={14} />
              {streamState.status === "submitting"
                ? "Đang gửi..."
                : streamState.status === "streaming"
                  ? "Đang stream..."
                  : "Gửi tin nhắn"}
            </Button>
          </div>
        </div>
      </form>

      <PrivacyDisclosureModal
        open={streamState.disclosurePrompt.open}
        onOpenChange={setDisclosureModalOpen}
        scope="WORKSPACE_OPERATION"
        declaredTier={credentialDeclaredTier}
        mixedTierWarning={streamState.disclosurePrompt.mixedTierWarning}
        disclosureVersion={streamState.disclosurePrompt.disclosureVersion}
        isSubmitting={isAcknowledgingDisclosure}
        onConfirm={(version) => {
          void confirmDisclosureAndRetry(version).then((ok) => {
            if (ok) clearComposerAttachments();
          });
        }}
      />

      <MainReferencePicker
        open={mainPickerOpen}
        onOpenChange={setMainPickerOpen}
        userId={userId}
        projectId={projectId}
        conversationId={conversationId}
        selectedRefs={pendingMainRefs.map((item) => item.ref)}
        onToggleRef={toggleMainRef}
      />

      <PromoteQuoteDialog
        key={promoteTarget?.quoteRefId ?? "promote-quote"}
        open={Boolean(promoteTarget)}
        onOpenChange={(nextOpen) => {
          if (!nextOpen) setPromoteTarget(null);
        }}
        userId={userId}
        projectId={projectId}
        quote={promoteTarget}
      />
    </div>
  );
}
