"use client";

import {
  useEffect,
  useRef,
  useState,
  type FormEvent,
  type KeyboardEvent,
} from "react";
import {
  AtSign,
  BookPlus,
  Bot,
  Quote,
  RefreshCw,
  Search,
  Send,
  ShieldCheck,
  Sparkles,
  SplitSquareHorizontal,
  Square,
  X,
} from "lucide-react";
import { AlertBanner, Skeleton, useToast } from "@/components/feedback";
import { Badge, Button, Select, Switch } from "@/components/ui";
import { MarkdownContent } from "@/components/ui/markdown-content";
import { createIdempotencyKey, getApiErrorMessage } from "@/lib/api/client";
import { PrivacyDisclosureModal } from "@/modules/account";
import {
  buildFallbackSotDraftFromTurn,
  findMatchingActiveSot,
  parseSotSuggestionFromReply,
  PromoteQuoteDialog,
  SotFormDialog,
  useCreateSotDecision,
  useKnowledgeItems,
  useRevokeSotDecision,
  useSotDecisions,
  useSupersedeSotDecision,
  type PromoteQuoteTarget,
  type SotDraftInput,
  type SotSuggestionDraft,
} from "@/modules/knowledge";
import type { SotDecisionView } from "@/modules/knowledge/api/sot.api";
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
import type { SubBranchOutline } from "../api/branch.api";
import { useBranchTurns } from "../hooks/use-branches";
import { BranchActionDialog, type BranchAction } from "./branch-action-dialog";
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
  projectStatus: string;
  conversationStatus: string;
  branch?: SubBranchOutline;
  onSelectBranch: (branch?: SubBranchOutline) => void;
  onSelectStage: (stageId: string) => void;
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

type ConfirmedSotRecord = {
  decisionId: string;
  title: string;
  autoCommitted?: boolean;
};

function TurnItem({
  turn,
  onOpenDualPane,
  onPromoteQuote,
  onOpenSotDraft,
  onQuickCommitSot,
  onRevokeSot,
  onDismissSotSuggestion,
  onOpenSotPanel,
  activeSotDecisions = [],
  confirmedSot,
  committingTurnId = null,
  revokingTurnId = null,
  autoCommitSot = false,
  onToggleAutoCommitSot,
  sotDismissed = false,
  canEditSot = false,
  scopeHint,
  sourceKind = "MAIN_TURN",
  actions,
}: {
  turn: Turn;
  sourceKind?: QuoteSourceKind;
  scopeHint?: string;
  actions?: React.ReactNode;
  onOpenDualPane: (sourceKind: QuoteSourceKind, sourceId: string) => void;
  onPromoteQuote: (quote: PromoteQuoteTarget) => void;
  onOpenSotDraft?: (turnId: string, draft: SotDraftInput) => void;
  onQuickCommitSot?: (
    turn: Turn,
    suggestion: SotSuggestionDraft,
    sourceKind: QuoteSourceKind,
    supersedeDecisionId: string | null,
  ) => void;
  onRevokeSot?: (turnId: string, decisionId: string) => void;
  onDismissSotSuggestion?: (turnId: string) => void;
  onOpenSotPanel?: () => void;
  activeSotDecisions?: SotDecisionView[];
  confirmedSot?: ConfirmedSotRecord;
  committingTurnId?: string | null;
  revokingTurnId?: string | null;
  autoCommitSot?: boolean;
  onToggleAutoCommitSot?: (enabled: boolean) => void;
  sotDismissed?: boolean;
  canEditSot?: boolean;
}) {
  const quoteMap = new Map<string, QuoteSaved>(
    turn.quotes.map((quote) => [quote.quoteRefId, quote]),
  );
  const parsedReply = parseSotSuggestionFromReply(turn.assistantText);
  const suggestion = parsedReply.suggestion;
  const evidenceKind =
    sourceKind === "SUB_BRANCH_TURN" ? "SUB_BRANCH_TURN" : "MAIN_TURN";
  const matchedSupersede =
    suggestion && suggestion.action === "SUPERSEDE"
      ? findMatchingActiveSot(activeSotDecisions, suggestion)
      : null;
  const [selectedSupersedeId, setSelectedSupersedeId] = useState<string>("");
  const chosenSupersedeId =
    selectedSupersedeId || matchedSupersede?.id || "";
  const needsTargetSelection = Boolean(
    !confirmedSot &&
      suggestion &&
      suggestion.action === "SUPERSEDE" &&
      !matchedSupersede &&
      activeSotDecisions.length > 0,
  );
  const isCommittingThis = committingTurnId === turn.id;
  const isRevokingThis = revokingTurnId === turn.id;

  const openSotWithTurn = () => {
    if (!onOpenSotDraft) return;
    const fallback = buildFallbackSotDraftFromTurn(turn, scopeHint);
    onOpenSotDraft(turn.id, {
      action: suggestion?.action ?? "CREATE",
      title: suggestion?.title || fallback.title,
      scopeDescription:
        suggestion?.scopeDescription || fallback.scopeDescription,
      decisionContent:
        suggestion?.decisionContent || fallback.decisionContent,
      rationale: suggestion?.rationale || fallback.rationale,
      targetTitle: suggestion?.targetTitle ?? null,
      evidences: [
        {
          evidenceKind,
          evidenceSourceId: turn.id,
          displayLabel: `Turn #${turn.sequenceNo}`,
        },
      ],
    });
  };

  return (
    <article className="space-y-5">
      <div className="flex justify-end">
        <div className="max-w-[85%] space-y-2.5 rounded-2xl border border-primary/15 bg-primary/[0.06] px-4 py-3 text-[15px] leading-relaxed text-foreground sm:max-w-[78%]">
          <div className="space-y-2.5">
            {turn.userContentBlocks.map((block, idx) => {
              if (block.type === "TEXT") {
                return (
                  <p
                    key={idx}
                    className="wrap-anywhere whitespace-pre-wrap leading-relaxed"
                  >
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
                  className="space-y-1.5 rounded-xl border border-border/80 bg-surface p-2.5 text-xs"
                >
                  <div className="flex flex-wrap items-center justify-between gap-1.5">
                    <span className="inline-flex items-center gap-1 font-medium text-foreground">
                      <Quote
                        size={12}
                        className="shrink-0 text-primary"
                        aria-hidden="true"
                      />
                      <span>
                        Trích dẫn ({quote?.sourceKind ?? "QUOTE_REF"})
                      </span>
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
                  <p className="wrap-anywhere whitespace-pre-wrap text-muted-foreground">
                    {preview}
                  </p>
                  {quote ? (
                    <div className="flex flex-wrap items-center gap-1.5 pt-0.5">
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        onClick={() =>
                          onOpenDualPane(quote.sourceKind, quote.sourceId)
                        }
                      >
                        <SplitSquareHorizontal size={12} aria-hidden="true" />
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
                        <BookPlus size={12} aria-hidden="true" />
                        Lưu vào KB
                      </Button>
                    </div>
                  ) : null}
                </div>
              );
            })}
          </div>

          {turn.mainReferences.length > 0 ? (
            <div className="flex flex-wrap gap-1.5 pt-0.5">
              {turn.mainReferences.map((ref, idx) => (
                <Badge
                  key={idx}
                  variant="outline"
                  className="max-w-full bg-surface font-mono text-[11px]"
                >
                  <AtSign size={11} className="shrink-0" aria-hidden="true" />
                  <span className="min-w-0 truncate">
                    {formatMainReferenceLabel(ref)}
                  </span>
                </Badge>
              ))}
            </div>
          ) : null}
        </div>
      </div>

      <div className="flex items-start gap-3">
        <div
          aria-hidden="true"
          className="mt-0.5 flex h-7 w-7 shrink-0 items-center justify-center rounded-lg border border-primary/20 bg-primary/10 text-primary"
        >
          <Bot size={15} />
        </div>

        <div className="min-w-0 flex-1 space-y-2">
          <div className="flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
            <span className="font-semibold text-foreground">
              ContextFlow AI
            </span>
            <Badge variant="outline" className="font-mono text-[11px]">
              Turn #{turn.sequenceNo}
            </Badge>
            <span className="font-mono text-[11px]">
              rev.{turn.sourceRevision}
            </span>
            <span>·</span>
            <span>{new Date(turn.createdAt).toLocaleString("vi-VN")}</span>
          </div>

          <MarkdownContent content={parsedReply.cleanMarkdown} />

          {suggestion && !sotDismissed ? (
            <div className="space-y-2 rounded-xl border border-primary/25 bg-primary/[0.04] p-3 text-xs">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-1.5 font-semibold text-foreground">
                  <ShieldCheck
                    size={15}
                    className="shrink-0 text-primary"
                    aria-hidden="true"
                  />
                  <span>Gợi ý chốt Source of Truth</span>
                </div>
                <div className="flex flex-wrap items-center gap-2">
                  <Badge
                    variant={
                      suggestion.action === "SUPERSEDE"
                        ? "warning"
                        : "secondary"
                    }
                  >
                    {suggestion.action === "SUPERSEDE"
                      ? "Thay thế SoT hiện hành"
                      : "Quyết định mới"}
                  </Badge>
                  {onToggleAutoCommitSot ? (
                    <label className="flex cursor-pointer items-center gap-1.5 text-[11px] text-muted-foreground">
                      <Switch
                        checked={autoCommitSot}
                        onCheckedChange={onToggleAutoCommitSot}
                      />
                      <span>Tự động chốt</span>
                    </label>
                  ) : null}
                </div>
              </div>

              <div className="space-y-1 text-foreground">
                <div className="font-semibold">{suggestion.title}</div>
                <div className="text-[11px] text-muted-foreground">
                  Phạm vi: {suggestion.scopeDescription}
                </div>
                <p className="whitespace-pre-wrap leading-relaxed">
                  {suggestion.decisionContent}
                </p>
                {suggestion.rationale ? (
                  <p className="text-[11px] text-muted-foreground">
                    Lý do: {suggestion.rationale}
                  </p>
                ) : null}
              </div>

              {needsTargetSelection ? (
                <Select
                  aria-label="Chọn SoT cần thay thế"
                  value={selectedSupersedeId}
                  onChange={(event) =>
                    setSelectedSupersedeId(event.target.value)
                  }
                  className="h-8 text-xs"
                >
                  <option value="">-- Tạo mới (không thay thế) --</option>
                  {activeSotDecisions.map((item) => (
                    <option key={item.id} value={item.id}>
                      {item.title} — {item.scopeDescription}
                    </option>
                  ))}
                </Select>
              ) : null}

              <div className="flex flex-wrap items-center gap-2 pt-1">
                {confirmedSot ? (
                  <>
                    <Badge variant="success">
                      {confirmedSot.autoCommitted
                        ? `AI đã tự chốt SoT: ${confirmedSot.title}`
                        : `Đã chốt vào SoT: ${confirmedSot.title}`}
                    </Badge>
                    {onOpenSotPanel ? (
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        onClick={onOpenSotPanel}
                      >
                        Xem bảng SoT
                      </Button>
                    ) : null}
                    {canEditSot && onRevokeSot ? (
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        disabled={isRevokingThis}
                        onClick={() =>
                          onRevokeSot(turn.id, confirmedSot.decisionId)
                        }
                      >
                        {isRevokingThis ? "Đang hoàn tác..." : "Hoàn tác"}
                      </Button>
                    ) : null}
                  </>
                ) : canEditSot ? (
                  <>
                    {onQuickCommitSot ? (
                      <Button
                        type="button"
                        size="sm"
                        disabled={isCommittingThis}
                        onClick={() =>
                          onQuickCommitSot(
                            turn,
                            suggestion,
                            sourceKind,
                            chosenSupersedeId || null,
                          )
                        }
                      >
                        <ShieldCheck size={13} aria-hidden="true" />
                        {isCommittingThis
                          ? "Đang chốt..."
                          : chosenSupersedeId
                            ? "Thay thế SoT ngay"
                            : "Chốt ngay"}
                      </Button>
                    ) : null}
                    {onOpenSotDraft ? (
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        disabled={isCommittingThis}
                        onClick={openSotWithTurn}
                      >
                        Sửa
                      </Button>
                    ) : null}
                    {onDismissSotSuggestion ? (
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        disabled={isCommittingThis}
                        onClick={() => onDismissSotSuggestion(turn.id)}
                      >
                        Bỏ qua
                      </Button>
                    ) : null}
                  </>
                ) : null}
              </div>
            </div>
          ) : null}

          <div className="flex flex-wrap items-center gap-1 pt-0.5">
            <Button
              type="button"
              variant="ghost"
              size="sm"
              title={
                sourceKind === "SUB_BRANCH_TURN"
                  ? "Mở Dual-Pane để trích dẫn lượt nhánh phụ này vào Main Stage"
                  : undefined
              }
              onClick={() => onOpenDualPane(sourceKind, turn.id)}
              className="h-7 px-2 text-xs text-muted-foreground hover:text-foreground"
            >
              {sourceKind === "SUB_BRANCH_TURN" ? (
                <>
                  <Quote size={12} aria-hidden="true" />
                  Trích dẫn vào Main
                </>
              ) : (
                <>
                  <SplitSquareHorizontal size={12} aria-hidden="true" />
                  Xem Dual-Pane
                </>
              )}
            </Button>
            {canEditSot && onOpenSotDraft ? (
              <Button
                type="button"
                variant="ghost"
                size="sm"
                onClick={openSotWithTurn}
                className="h-7 px-2 text-xs text-muted-foreground hover:text-foreground"
              >
                <ShieldCheck size={12} aria-hidden="true" />
                Chốt làm SoT
              </Button>
            ) : null}
            {actions}
          </div>
        </div>
      </div>
    </article>
  );
}

export function StageChatPanel({
  userId,
  projectId,
  conversationId,
  stageId,
  stageStatus,
  projectStatus,
  conversationStatus,
  branch,
  onSelectBranch,
  onSelectStage,
  pendingQuotes = [],
  onRemovePendingQuote,
  onClearPendingQuotes,
}: StageChatPanelProps) {
  const { toast } = useToast();
  const [branchAction, setBranchAction] = useState<BranchAction>();
  const [draftText, setDraftText] = useState("");
  const [mainPickerOpen, setMainPickerOpen] = useState(false);
  const [pendingMainRefs, setPendingMainRefs] = useState<SelectedMainRefItem[]>(
    [],
  );
  const [promoteTarget, setPromoteTarget] = useState<PromoteQuoteTarget | null>(
    null,
  );
  const [sotDraftState, setSotDraftState] = useState<{
    turnId: string;
    draft: SotDraftInput;
  } | null>(null);
  const [confirmedSotTurns, setConfirmedSotTurns] = useState<
    Record<string, ConfirmedSotRecord>
  >({});
  const [dismissedSotTurns, setDismissedSotTurns] = useState<
    Record<string, boolean>
  >({});
  const [committingTurnId, setCommittingTurnId] = useState<string | null>(null);
  const [revokingTurnId, setRevokingTurnId] = useState<string | null>(null);

  const openDualPane = useWorkspaceUi((state) => state.openDualPane);
  const setRightPanelOpen = useWorkspaceUi((state) => state.setRightPanelOpen);
  const setRightPanelTab = useWorkspaceUi((state) => state.setRightPanelTab);
  const toggleRightPanelTab = useWorkspaceUi(
    (state) => state.toggleRightPanelTab,
  );
  const setCommandPaletteOpen = useWorkspaceUi(
    (state) => state.setCommandPaletteOpen,
  );
  const autoCommitSot = useWorkspaceUi((state) => state.autoCommitSot);
  const setAutoCommitSot = useWorkspaceUi((state) => state.setAutoCommitSot);
  const hydrateAutoCommitSot = useWorkspaceUi(
    (state) => state.hydrateAutoCommitSot,
  );

  useEffect(() => {
    hydrateAutoCommitSot();
  }, [hydrateAutoCommitSot]);

  const { data: activeSotList } = useSotDecisions(userId, projectId, false);
  const { data: kbList } = useKnowledgeItems(userId, projectId);
  const createSotMutation = useCreateSotDecision(userId, projectId);
  const supersedeSotMutation = useSupersedeSotDecision(userId, projectId);
  const revokeSotMutation = useRevokeSotDecision(userId, projectId);

  const sotIdempotencyByTurnRef = useRef<Record<string, string>>({});
  const autoCommittedTurnIdsRef = useRef<Set<string>>(new Set());

  const feedEndRef = useRef<HTMLDivElement>(null);
  const textareaRef = useRef<HTMLTextAreaElement>(null);

  const {
    data: turnsPage,
    isLoading: turnsLoading,
    error: turnsError,
  } = useStageTurns(userId, projectId, branch ? undefined : stageId, {
    limit: 50,
  });
  const branchTurns = useBranchTurns(
    userId,
    projectId,
    conversationId,
    stageId,
    branch?.id,
  );
  const anchor = branchTurns.data?.pages[0]?.anchor;

  const {
    data: indicator,
    isLoading: indicatorLoading,
    error: indicatorError,
  } = useContextIndicator(
    userId,
    projectId,
    conversationId,
    stageId,
    branch?.id,
  );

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
    subBranchId: branch?.id,
  });

  const turns = branch
    ? (branchTurns.data?.pages.flatMap((page) => page.items) ?? [])
    : (turnsPage?.items ?? []);
  const historyError = branch ? branchTurns.error : turnsError;
  const isBusy =
    streamState.status === "submitting" ||
    streamState.status === "streaming" ||
    streamState.status === "cancelling";
  const stageAvailable =
    stageStatus === "ACTIVE" || stageStatus === "LOCKED_READONLY";
  const canEdit =
    projectStatus === "ACTIVE" &&
    conversationStatus === "ACTIVE" &&
    stageAvailable;
  const blockedStatus =
    projectStatus !== "ACTIVE"
      ? projectStatus
      : conversationStatus !== "ACTIVE"
        ? conversationStatus
        : stageAvailable && branch?.status
          ? branch.status
          : stageStatus;
  const isStageActive =
    canEdit &&
    (branch
      ? !branch.status || branch.status === "ACTIVE"
      : stageStatus === "ACTIVE");
  const completedTurnAlreadyInHistory = Boolean(
    streamState.completedMeta?.turnId &&
      turns.some((turn) => turn.id === streamState.completedMeta?.turnId),
  );
  const showPendingBubble =
    streamState.status !== "idle" &&
    Boolean(streamState.pendingUserText) &&
    !(streamState.status === "completed" && completedTurnAlreadyInHistory);
  const canEditSot =
    projectStatus === "ACTIVE" && conversationStatus === "ACTIVE";
  const sotScopeHint = branch ? `Nhánh phụ: ${branch.title}` : "Toàn dự án";
  const activeSotDecisions = (activeSotList?.items ?? []).filter(
    (d) => d.status === "ACTIVE",
  );
  const persistedSotByTurnId = new Map<string, ConfirmedSotRecord>();
  for (const decision of activeSotDecisions) {
    for (const ev of decision.evidences) {
      if (
        (ev.evidenceKind === "MAIN_TURN" ||
          ev.evidenceKind === "SUB_BRANCH_TURN") &&
        !persistedSotByTurnId.has(ev.evidenceSourceId)
      ) {
        persistedSotByTurnId.set(ev.evidenceSourceId, {
          decisionId: decision.id,
          title: decision.title,
        });
      }
    }
  }

  const commitSuggestionDirect = (
    turn: Turn,
    suggestion: SotSuggestionDraft,
    targetSourceKind: QuoteSourceKind,
    supersedeDecisionId: string | null,
    autoCommitted: boolean,
  ) => {
    const idempotencyKey =
      sotIdempotencyByTurnRef.current[turn.id] ?? createIdempotencyKey();
    sotIdempotencyByTurnRef.current[turn.id] = idempotencyKey;
    const evidenceKind: "MAIN_TURN" | "SUB_BRANCH_TURN" =
      targetSourceKind === "SUB_BRANCH_TURN" ? "SUB_BRANCH_TURN" : "MAIN_TURN";
    const input = {
      userConfirmed: true,
      title: suggestion.title.trim(),
      scopeDescription: suggestion.scopeDescription.trim() || "Toàn dự án",
      decisionContent: suggestion.decisionContent.trim(),
      rationale:
        suggestion.rationale.trim() ||
        "Xác nhận từ đề xuất của AI trong hội thoại.",
      evidences: [
        {
          evidenceKind,
          evidenceSourceId: turn.id,
          displayLabel: `Turn #${turn.sequenceNo}`,
        },
      ],
    };

    setCommittingTurnId(turn.id);
    if (supersedeDecisionId) {
      supersedeSotMutation.mutate(
        { decisionId: supersedeDecisionId, input, idempotencyKey },
        {
          onSuccess: (created) => {
            setCommittingTurnId((prev) => (prev === turn.id ? null : prev));
            setConfirmedSotTurns((prev) => ({
              ...prev,
              [turn.id]: {
                decisionId: created.id,
                title: created.title,
                autoCommitted,
              },
            }));
            toast({
              title: autoCommitted
                ? "AI đã tự động thay thế SoT"
                : "Đã thay thế quyết định SoT",
              variant: "success",
            });
          },
          onError: (err) => {
            setCommittingTurnId((prev) => (prev === turn.id ? null : prev));
            toast({
              title: "Không thể Supersede SoT",
              description: getApiErrorMessage(err),
              variant: "destructive",
            });
          },
        },
      );
    } else {
      createSotMutation.mutate(
        { input, idempotencyKey },
        {
          onSuccess: (created) => {
            setCommittingTurnId((prev) => (prev === turn.id ? null : prev));
            setConfirmedSotTurns((prev) => ({
              ...prev,
              [turn.id]: {
                decisionId: created.id,
                title: created.title,
                autoCommitted,
              },
            }));
            toast({
              title: autoCommitted
                ? "AI đã tự động chốt SoT"
                : "Đã chốt quyết định vào SoT",
              variant: "success",
            });
          },
          onError: (err) => {
            setCommittingTurnId((prev) => (prev === turn.id ? null : prev));
            toast({
              title: "Không thể tạo SoT",
              description: getApiErrorMessage(err),
              variant: "destructive",
            });
          },
        },
      );
    }
  };

  const revokeConfirmedTurnSot = (turnId: string, decisionId: string) => {
    setRevokingTurnId(turnId);
    revokeSotMutation.mutate(
      { decisionId },
      {
        onSuccess: () => {
          setRevokingTurnId((prev) => (prev === turnId ? null : prev));
          setConfirmedSotTurns((prev) => {
            const next = { ...prev };
            delete next[turnId];
            return next;
          });
          toast({
            title: "Đã hoàn tác quyết định SoT",
            variant: "success",
          });
        },
        onError: (err) => {
          setRevokingTurnId((prev) => (prev === turnId ? null : prev));
          toast({
            title: "Không thể hoàn tác SoT",
            description: getApiErrorMessage(err),
            variant: "destructive",
          });
        },
      },
    );
  };

  const completedTurnIdForAutoSot =
    streamState.status === "completed" ? streamState.completedMeta?.turnId : null;
  const completedTurnForAutoSot = completedTurnIdForAutoSot
    ? turns.find((t) => t.id === completedTurnIdForAutoSot)
    : undefined;

  useEffect(() => {
    if (!autoCommitSot || !canEditSot || !completedTurnForAutoSot) return;
    const turnId = completedTurnForAutoSot.id;
    if (
      autoCommittedTurnIdsRef.current.has(turnId) ||
      dismissedSotTurns[turnId] ||
      confirmedSotTurns[turnId] ||
      persistedSotByTurnId.has(turnId)
    ) {
      return;
    }
    const parsed = parseSotSuggestionFromReply(
      completedTurnForAutoSot.assistantText,
    );
    if (!parsed.suggestion) return;

    let supersedeTargetId: string | null = null;
    if (
      parsed.suggestion.action === "SUPERSEDE" &&
      activeSotDecisions.length > 0
    ) {
      const matched = findMatchingActiveSot(
        activeSotDecisions,
        parsed.suggestion,
      );
      if (!matched) {
        return;
      }
      supersedeTargetId = matched.id;
    }

    autoCommittedTurnIdsRef.current.add(turnId);
    commitSuggestionDirect(
      completedTurnForAutoSot,
      parsed.suggestion,
      branch ? "SUB_BRANCH_TURN" : "MAIN_TURN",
      supersedeTargetId,
      true,
    );
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [autoCommitSot, canEditSot, completedTurnForAutoSot]);

  useEffect(() => {
    if (
      turns.length === 0 &&
      streamState.status !== "submitting" &&
      streamState.status !== "streaming"
    ) {
      return;
    }
    const prefersReduced =
      typeof window !== "undefined" &&
      window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
    feedEndRef.current?.scrollIntoView({
      behavior: prefersReduced ? "auto" : "smooth",
      block: "end",
    });
  }, [turns.length, streamState.status]);

  const adjustTextareaHeight = () => {
    const el = textareaRef.current;
    if (!el) return;
    el.style.height = "auto";
    el.style.height = `${Math.min(el.scrollHeight, 200)}px`;
  };

  const clearComposerAttachments = () => {
    setDraftText("");
    setPendingMainRefs([]);
    onClearPendingQuotes?.();
    if (textareaRef.current) {
      textareaRef.current.style.height = "auto";
    }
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
    if (event.nativeEvent.isComposing) return;
    if (
      (event.key === "Enter" && !event.shiftKey) ||
      ((event.ctrlKey || event.metaKey) && event.key === "Enter")
    ) {
      event.preventDefault();
      void submitCurrentDraft();
    }
  };

  return (
    <div className="flex h-full min-h-0 flex-col bg-surface">
      {branchAction && (
        <BranchActionDialog
          action={branchAction}
          userId={userId}
          projectId={projectId}
          conversationId={conversationId}
          stageId={stageId}
          branch={branch}
          turns={turns}
          onClose={() => setBranchAction(undefined)}
          onSelectBranch={onSelectBranch}
          onSelectStage={onSelectStage}
        />
      )}
      <div className="shrink-0">
        <div className="mx-auto flex max-w-4xl flex-wrap items-center gap-2 px-4 pt-2 sm:px-6">
          {branch ? (
            <>
              <Badge variant="secondary">Nhánh phụ</Badge>
              <span className="max-w-full truncate text-sm font-medium">
                {branch.title}
              </span>
              <Button
                size="sm"
                variant="ghost"
                onClick={() => onSelectBranch()}
              >
                Về Main
              </Button>
              {canEdit && (
                <Button
                  size="sm"
                  variant="ghost"
                  onClick={() => setBranchAction({ kind: "edit" })}
                >
                  Chỉnh sửa
                </Button>
              )}
              {canEdit && (
                <Button
                  size="sm"
                  variant="ghost"
                  onClick={() => setBranchAction({ kind: "delete" })}
                >
                  Xóa nhánh
                </Button>
              )}
              {isStageActive && (
                <Button
                  size="sm"
                  variant="ghost"
                  disabled={!turns.length}
                  onClick={() => setBranchAction({ kind: "merge" })}
                >
                  Lưu vào KB
                </Button>
              )}
              {isStageActive && (
                <Button
                  size="sm"
                  variant="ghost"
                  disabled={!turns.length}
                  onClick={() => setBranchAction({ kind: "condense" })}
                >
                  Cô đọng vào KB
                </Button>
              )}
              <p className="basis-full text-xs text-muted-foreground">
                Nội dung nhánh phụ chỉ vào KB khi bạn xác nhận lưu; nhấn
                &apos;Trích dẫn vào Main&apos; trên từng lượt để đưa sang Main
                Stage.
              </p>
            </>
          ) : (
            canEdit && (
              <>
                {isStageActive && (
                  <Button
                    size="sm"
                    variant="ghost"
                    onClick={() => setBranchAction({ kind: "rollover" })}
                  >
                    Rollover
                  </Button>
                )}
                <Button
                  size="sm"
                  variant="ghost"
                  onClick={() => setBranchAction({ kind: "macro-fork" })}
                >
                  Macro-Fork
                </Button>
              </>
            )
          )}
        </div>
        <ContextIndicatorBar
          indicator={indicator}
          isLoading={indicatorLoading}
          error={indicatorError}
        />

        {!isStageActive ? (
          <div className="mx-auto w-full max-w-4xl px-4 pt-3 sm:px-6">
            <AlertBanner
              variant="warning"
              title="Phạm vi chat đang ở chế độ chỉ đọc"
              description={`Trạng thái: ${blockedStatus}. Không thể gửi thêm tin nhắn trong phạm vi này.`}
            />
          </div>
        ) : null}
      </div>

      <div className="min-h-0 flex-1 overflow-y-auto">
        <div className="mx-auto flex w-full max-w-4xl flex-col gap-6 px-4 py-6 sm:px-6">
          {anchor && (
            <details
              open
              className="rounded-xl border border-border bg-background px-4 py-3"
            >
              <summary className="cursor-pointer text-sm font-medium">
                Lượt neo từ Main · #{anchor.sequenceNo}
              </summary>
              <div className="mt-4">
                <TurnItem
                  turn={anchor}
                  onOpenDualPane={openDualPane}
                  onPromoteQuote={setPromoteTarget}
                  canEditSot={canEditSot}
                  scopeHint="Toàn dự án"
                  activeSotDecisions={activeSotDecisions}
                  confirmedSot={
                    confirmedSotTurns[anchor.id] ??
                    persistedSotByTurnId.get(anchor.id)
                  }
                  committingTurnId={committingTurnId}
                  revokingTurnId={revokingTurnId}
                  autoCommitSot={autoCommitSot}
                  onToggleAutoCommitSot={setAutoCommitSot}
                  sotDismissed={Boolean(dismissedSotTurns[anchor.id])}
                  onQuickCommitSot={(t, suggestion, kind, supersedeId) =>
                    commitSuggestionDirect(t, suggestion, kind, supersedeId, false)
                  }
                  onRevokeSot={revokeConfirmedTurnSot}
                  onOpenSotDraft={(turnId, draft) =>
                    setSotDraftState({ turnId, draft })
                  }
                  onDismissSotSuggestion={(turnId) =>
                    setDismissedSotTurns((prev) => ({
                      ...prev,
                      [turnId]: true,
                    }))
                  }
                  onOpenSotPanel={() => {
                    setRightPanelTab("sot");
                    setRightPanelOpen(true);
                  }}
                />
              </div>
            </details>
          )}
          {(branch ? branchTurns.isLoading : turnsLoading) ? (
            <div className="space-y-4">
              <Skeleton className="ml-auto h-20 w-2/3 rounded-2xl" />
              <Skeleton className="h-32 w-full rounded-2xl" />
            </div>
          ) : historyError && turns.length === 0 ? (
            <AlertBanner
              variant="destructive"
              title="Không thể tải lịch sử hội thoại"
              description={getApiErrorMessage(historyError)}
            />
          ) : turns.length === 0 && !showPendingBubble ? (
            <div className="flex min-h-[42vh] flex-col items-center justify-center px-4 py-10 text-center">
              <div className="mb-4 flex h-12 w-12 items-center justify-center rounded-2xl border border-primary/20 bg-primary/10 text-primary">
                <Sparkles size={22} aria-hidden="true" />
              </div>
              <h2 className="text-xl font-semibold text-foreground">
                {branch
                  ? "Bắt đầu trao đổi trong nhánh phụ"
                  : "Sẵn sàng trao đổi trên Main Stage"}
              </h2>
              <p className="mt-2 max-w-md text-sm leading-relaxed text-muted-foreground">
                Đặt câu hỏi bên dưới, gắn tham chiếu{" "}
                <span className="font-mono text-foreground">@Main</span> hoặc mở
                bảng tri thức bên phải để tra cứu SoT và trích dẫn tài liệu.
              </p>
              <div className="mt-5 flex flex-wrap items-center justify-center gap-2">
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  disabled={!isStageActive || isBusy}
                  onClick={() => setMainPickerOpen(true)}
                >
                  <AtSign size={14} aria-hidden="true" />
                  Chọn @Main
                </Button>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => toggleRightPanelTab("sot")}
                >
                  <ShieldCheck size={14} aria-hidden="true" />
                  Mở Source of Truth
                </Button>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => setCommandPaletteOpen(true)}
                >
                  <Search size={14} aria-hidden="true" />
                  Tìm kiếm (Ctrl+K)
                </Button>
              </div>
            </div>
          ) : (
            <div className="space-y-8">
              {turnsPage?.hasMore ? (
                <p className="text-center text-xs text-muted-foreground">
                  Đang hiển thị {turns.length} lượt trao đổi gần nhất theo thứ
                  tự tăng dần.
                </p>
              ) : null}
              {turns.map((turn) => (
                <TurnItem
                  key={turn.id}
                  turn={turn}
                  sourceKind={branch ? "SUB_BRANCH_TURN" : "MAIN_TURN"}
                  actions={
                    isStageActive &&
                    (branch ? (
                      <Button
                        size="sm"
                        variant="ghost"
                        onClick={() =>
                          setBranchAction({ kind: "deleteTurn", turn })
                        }
                      >
                        Xóa lượt
                      </Button>
                    ) : (
                      <>
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={() =>
                            setBranchAction({ kind: "create", turn })
                          }
                        >
                          Tạo nhánh phụ
                        </Button>
                        <Button
                          size="sm"
                          variant="ghost"
                          disabled={
                            !turns.some(
                              (candidate) =>
                                candidate.sequenceNo > turn.sequenceNo,
                            )
                          }
                          onClick={() =>
                            setBranchAction({ kind: "retroactive", turn })
                          }
                        >
                          Tách nhánh hồi tố
                        </Button>
                      </>
                    ))
                  }
                  onOpenDualPane={openDualPane}
                  onPromoteQuote={setPromoteTarget}
                  canEditSot={canEditSot}
                  scopeHint={sotScopeHint}
                  activeSotDecisions={activeSotDecisions}
                  confirmedSot={
                    confirmedSotTurns[turn.id] ??
                    persistedSotByTurnId.get(turn.id)
                  }
                  committingTurnId={committingTurnId}
                  revokingTurnId={revokingTurnId}
                  autoCommitSot={autoCommitSot}
                  onToggleAutoCommitSot={setAutoCommitSot}
                  sotDismissed={Boolean(dismissedSotTurns[turn.id])}
                  onQuickCommitSot={(t, suggestion, kind, supersedeId) =>
                    commitSuggestionDirect(t, suggestion, kind, supersedeId, false)
                  }
                  onRevokeSot={revokeConfirmedTurnSot}
                  onOpenSotDraft={(turnId, draft) =>
                    setSotDraftState({ turnId, draft })
                  }
                  onDismissSotSuggestion={(turnId) =>
                    setDismissedSotTurns((prev) => ({
                      ...prev,
                      [turnId]: true,
                    }))
                  }
                  onOpenSotPanel={() => {
                    setRightPanelTab("sot");
                    setRightPanelOpen(true);
                  }}
                />
              ))}
            </div>
          )}

          {branchTurns.hasNextPage && (
            <Button
              className="self-center"
              variant="outline"
              size="sm"
              disabled={branchTurns.isFetchingNextPage}
              onClick={() => void branchTurns.fetchNextPage()}
            >
              {branchTurns.isFetchingNextPage
                ? "Đang tải…"
                : "Tải thêm lượt trao đổi"}
            </Button>
          )}
          {branchTurns.isFetchNextPageError && (
            <AlertBanner
              variant="destructive"
              title="Không thể tải thêm"
              description={getApiErrorMessage(branchTurns.error)}
            />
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
                          comp.status === "UNAVAILABLE"
                            ? "destructive"
                            : "warning"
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
                  ? "Ngữ cảnh đã gần ngưỡng soft cap — nên cân nhắc Rollover sang Stage mới."
                  : null,
              ]
                .filter(Boolean)
                .join(" ")}
            />
          ) : null}

          {showPendingBubble ? (
            <div className="space-y-5">
              <div className="flex justify-end">
                <div className="max-w-[85%] rounded-2xl border border-primary/20 bg-primary/[0.06] px-4 py-3 text-[15px] leading-relaxed text-foreground sm:max-w-[78%]">
                  <p className="wrap-anywhere whitespace-pre-wrap">
                    {streamState.pendingUserText}
                  </p>
                </div>
              </div>

              <div className="flex items-start gap-3">
                <div
                  aria-hidden="true"
                  className="mt-0.5 flex h-7 w-7 shrink-0 items-center justify-center rounded-lg border border-primary/20 bg-primary/10 text-primary"
                >
                  <Bot size={15} />
                </div>

                <div className="min-w-0 flex-1 space-y-2">
                  <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-semibold text-foreground">
                        ContextFlow AI
                      </span>
                      <Badge variant={isBusy ? "default" : "secondary"}>
                        {streamState.status === "submitting"
                          ? "Đang gửi yêu cầu..."
                          : streamState.status === "streaming"
                            ? "Đang trả lời (SSE)..."
                            : streamState.status === "cancelling"
                              ? "Đang hủy yêu cầu..."
                              : streamState.status === "completed"
                                ? "Đã hoàn tất"
                                : streamState.status === "cancelled"
                                  ? `Đã hủy (${streamState.cancelReason ?? "CANCELLED"})`
                                  : "Gặp lỗi"}
                      </Badge>
                      {isBusy ? (
                        <span
                          aria-hidden="true"
                          className="inline-block h-2 w-2 animate-pulse rounded-full bg-primary"
                        />
                      ) : null}
                    </div>

                    <div className="flex items-center gap-2">
                      {streamState.startedMeta ? (
                        <span className="font-mono text-[11px] text-muted-foreground">
                          ~
                          {streamState.startedMeta.estimatedInputTokens.toLocaleString(
                            "vi-VN",
                          )}{" "}
                          tokens ·{" "}
                          {streamState.startedMeta.effectivePrivacyTier}
                        </span>
                      ) : null}
                      {streamState.status === "streaming" &&
                      streamState.requestId ? (
                        <Button
                          type="button"
                          variant="outline"
                          size="sm"
                          onClick={() => void cancelActiveRequest()}
                        >
                          <Square size={12} aria-hidden="true" />
                          Dừng
                        </Button>
                      ) : null}
                    </div>
                  </div>

                  {streamState.streamingText ? (
                    (() => {
                      const parsedStream = parseSotSuggestionFromReply(
                        streamState.streamingText,
                      );
                      return (
                        <div className="space-y-2">
                          <MarkdownContent content={parsedStream.cleanMarkdown} />
                          {parsedStream.hasIncompleteSuggestionBlock ? (
                            <p className="text-xs text-muted-foreground">
                              Đang tạo gợi ý Source of Truth...
                            </p>
                          ) : null}
                        </div>
                      );
                    })()
                  ) : (
                    <div className="wrap-anywhere whitespace-pre-wrap text-[15px] leading-7 text-foreground">
                      <span className="text-muted-foreground">
                        {streamState.status === "cancelled"
                          ? "Yêu cầu đã được hủy trước khi tạo phản hồi hoàn chỉnh."
                          : "Đang chờ phản hồi từ mô hình..."}
                      </span>
                    </div>
                  )}
                </div>
              </div>
            </div>
          ) : null}

          {streamState.completedMeta ? (
            <div className="flex flex-wrap items-center gap-2 rounded-xl border border-border bg-muted/25 px-3 py-2 text-xs text-muted-foreground">
              <Badge variant="outline">
                {streamState.completedMeta.modelUsed}
              </Badge>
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
                    <RefreshCw size={13} aria-hidden="true" />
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
                    <RefreshCw size={13} aria-hidden="true" />
                    Kết nối lại luồng
                  </Button>
                ) : streamState.recoveryAction === "sync" ? (
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={syncActiveRequestStatus}
                  >
                    <RefreshCw size={13} aria-hidden="true" />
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
                    <RefreshCw size={13} aria-hidden="true" />
                    Thử lại
                  </Button>
                ) : null
              }
            />
          ) : null}

          <div ref={feedEndRef} className="h-px" />
        </div>
      </div>

      <div className="shrink-0 border-t border-border/60 bg-surface/95 px-4 py-3 sm:px-6">
        <div className="mx-auto w-full max-w-4xl">
          <form
            onSubmit={handleSubmit}
            className="rounded-2xl border border-border bg-surface shadow-xs transition-shadow focus-within:border-primary/50 focus-within:ring-2 focus-within:ring-primary/15"
          >
            {pendingQuotes.length > 0 || pendingMainRefs.length > 0 ? (
              <div className="space-y-1.5 border-b border-border/60 px-3.5 py-2.5 text-xs">
                {pendingQuotes.length > 0 ? (
                  <div className="flex flex-wrap gap-1.5">
                    {pendingQuotes.map((quote) => (
                      <span
                        key={quote.quoteRefId}
                        className="inline-flex max-w-full items-center gap-1.5 rounded-full border border-primary/30 bg-primary/5 px-2.5 py-0.5 text-foreground"
                      >
                        <Quote
                          size={11}
                          className="shrink-0 text-primary"
                          aria-hidden="true"
                        />
                        <span className="shrink-0 font-mono text-[10px] text-muted-foreground">
                          {quote.sourceKind} [{quote.locator.charStart}..
                          {quote.locator.charEnd}]
                        </span>
                        <span className="min-w-0 max-w-44 truncate">
                          {quote.snapshotText}
                        </span>
                        {onRemovePendingQuote ? (
                          <button
                            type="button"
                            aria-label="Gỡ trích dẫn"
                            onClick={() =>
                              onRemovePendingQuote(quote.quoteRefId)
                            }
                            className="shrink-0 cursor-pointer rounded-full p-0.5 text-muted-foreground hover:text-foreground"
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
                        className="inline-flex max-w-full items-center gap-1.5 rounded-full border border-border bg-muted/40 px-2.5 py-0.5 text-foreground"
                      >
                        <AtSign
                          size={11}
                          className="shrink-0 text-primary"
                          aria-hidden="true"
                        />
                        <span className="shrink-0 font-mono text-[10px] text-muted-foreground">
                          {item.ref.granularity}
                        </span>
                        <span className="min-w-0 max-w-48 truncate">
                          {item.label}
                        </span>
                        <button
                          type="button"
                          aria-label="Gỡ tham chiếu @Main"
                          onClick={() => toggleMainRef(item.ref, item.label)}
                          className="shrink-0 cursor-pointer rounded-full p-0.5 text-muted-foreground hover:text-foreground"
                        >
                          <X size={11} />
                        </button>
                      </span>
                    ))}
                  </div>
                ) : null}
              </div>
            ) : null}

            <textarea
              ref={textareaRef}
              value={draftText}
              onChange={(event) => {
                setDraftText(event.target.value);
                adjustTextareaHeight();
              }}
              onKeyDown={handleKeyDown}
              rows={2}
              aria-label={
                branch
                  ? "Nội dung tin nhắn cho nhánh phụ"
                  : "Nội dung tin nhắn cho Main Stage"
              }
              placeholder={
                isStageActive
                  ? "Nhắn tin cho ContextFlow AI..."
                  : "Phạm vi chat hiện chỉ đọc."
              }
              disabled={!isStageActive || isBusy}
              className="max-h-[200px] min-h-[52px] w-full resize-none bg-transparent px-4 pt-3 pb-1.5 text-[15px] leading-relaxed text-foreground placeholder:text-muted-foreground focus:outline-none disabled:cursor-not-allowed disabled:opacity-60"
            />

            <div className="flex flex-wrap items-center justify-between gap-2 px-3 pb-2.5 pt-1">
              <div className="flex items-center gap-1.5">
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  disabled={!isStageActive || isBusy}
                  onClick={() => setMainPickerOpen(true)}
                  className="h-8 rounded-lg px-2.5 text-xs font-medium text-muted-foreground hover:text-foreground"
                >
                  <AtSign size={14} aria-hidden="true" />
                  <span>
                    @Main
                    {pendingMainRefs.length > 0
                      ? ` (${pendingMainRefs.length})`
                      : ""}
                  </span>
                </Button>
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  aria-label="Tìm kiếm toàn Project"
                  title="Tìm kiếm toàn Project (Ctrl+K)"
                  onClick={() => setCommandPaletteOpen(true)}
                  className="h-8 w-8 rounded-lg text-muted-foreground hover:text-foreground"
                >
                  <Search size={14} />
                </Button>
              </div>

              <div className="flex items-center gap-2">
                <span className="hidden text-[11px] text-muted-foreground sm:inline">
                  Enter gửi · Shift+Enter xuống dòng
                </span>
                {isBusy && streamState.requestId ? (
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    disabled={streamState.status === "cancelling"}
                    onClick={() => void cancelActiveRequest()}
                  >
                    <Square size={12} aria-hidden="true" />
                    {streamState.status === "cancelling"
                      ? "Đang hủy..."
                      : "Dừng"}
                  </Button>
                ) : null}
                <Button
                  type="submit"
                  size="sm"
                  disabled={!isStageActive || isBusy || !draftText.trim()}
                  className="rounded-xl px-3.5"
                >
                  <Send size={14} aria-hidden="true" />
                  {streamState.status === "submitting"
                    ? "Đang gửi..."
                    : streamState.status === "streaming"
                      ? "Đang stream..."
                      : "Gửi"}
                </Button>
              </div>
            </div>
          </form>
        </div>
      </div>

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

      <SotFormDialog
        key={
          sotDraftState
            ? `${sotDraftState.turnId}-${sotDraftState.draft.title}`
            : "chat-sot-draft"
        }
        open={Boolean(sotDraftState)}
        onOpenChange={(nextOpen) => {
          if (!nextOpen) setSotDraftState(null);
        }}
        initialDraft={sotDraftState?.draft ?? null}
        activeDecisions={activeSotList?.items ?? []}
        stageTurns={
          branch
            ? []
            : turns.map((t) => ({ id: t.id, sequenceNo: t.sequenceNo }))
        }
        kbItems={(kbList?.items ?? []).map((item) => ({
          id: item.id,
          title: item.title,
        }))}
        isSubmitting={
          createSotMutation.isPending || supersedeSotMutation.isPending
        }
        onSubmit={(values, idempotencyKey, supersedeDecisionId) => {
          const activeTurnId = sotDraftState?.turnId;
          if (supersedeDecisionId) {
            supersedeSotMutation.mutate(
              {
                decisionId: supersedeDecisionId,
                input: values,
                idempotencyKey,
              },
              {
                onSuccess: (created) => {
                  if (activeTurnId) {
                    setConfirmedSotTurns((prev) => ({
                      ...prev,
                      [activeTurnId]: {
                        decisionId: created.id,
                        title: created.title,
                        autoCommitted: false,
                      },
                    }));
                  }
                  setSotDraftState(null);
                  toast({
                    title: "Đã thay thế quyết định SoT",
                    variant: "success",
                  });
                },
                onError: (err) => {
                  toast({
                    title: "Không thể Supersede SoT",
                    description: getApiErrorMessage(err),
                    variant: "destructive",
                  });
                },
              },
            );
          } else {
            createSotMutation.mutate(
              { input: values, idempotencyKey },
              {
                onSuccess: (created) => {
                  if (activeTurnId) {
                    setConfirmedSotTurns((prev) => ({
                      ...prev,
                      [activeTurnId]: {
                        decisionId: created.id,
                        title: created.title,
                        autoCommitted: false,
                      },
                    }));
                  }
                  setSotDraftState(null);
                  toast({
                    title: "Đã lưu quyết định vào Source of Truth",
                    variant: "success",
                  });
                },
                onError: (err) => {
                  toast({
                    title: "Không thể tạo SoT",
                    description: getApiErrorMessage(err),
                    variant: "destructive",
                  });
                },
              },
            );
          }
        }}
      />
    </div>
  );
}
