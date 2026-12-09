"use client";

import { useRef, useState } from "react";
import { AlertTriangle, Quote, SplitSquareHorizontal, X } from "lucide-react";
import {
  AlertBanner,
  EmptyState,
  Skeleton,
  useToast,
} from "@/components/feedback";
import { Badge, Button } from "@/components/ui";
import {
  getApiErrorMessage,
  hasApiErrorCode,
  isApiError,
} from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";
import { buildQuoteSelection, normalizeLf } from "@/lib/quote";
import { useWorkspaceUi } from "@/store/workspace-ui.store";
import { useDualPaneSource } from "../hooks/use-navigation";

export type QuoteInputPayload = components["schemas"]["QuoteInput"];

export interface DualPaneViewerProps {
  userId: string;
  projectId: string;
  isInSubBranch?: boolean;
  onAttachQuote?: (
    quote: QuoteInputPayload,
    target?: "main" | "current",
  ) => void;
}

interface TextSelectionRange {
  sourceKey: string;
  start: number;
  end: number;
}

export function DualPaneViewer({
  userId,
  projectId,
  isInSubBranch = false,
  onAttachQuote,
}: DualPaneViewerProps) {
  const { toast } = useToast();
  const dualPaneSource = useWorkspaceUi((state) => state.dualPaneSource);
  const closeDualPane = useWorkspaceUi((state) => state.closeDualPane);
  const textareaRef = useRef<HTMLTextAreaElement>(null);

  const [selectionRange, setSelectionRange] =
    useState<TextSelectionRange | null>(null);
  const [attaching, setAttaching] = useState(false);

  const {
    data: source,
    isLoading,
    error,
  } = useDualPaneSource(
    userId,
    projectId,
    dualPaneSource?.sourceKind,
    dualPaneSource?.sourceId,
  );

  if (!dualPaneSource) {
    return (
      <EmptyState
        icon={<SplitSquareHorizontal size={20} />}
        title="Dual-Pane đang đóng"
        description="Nhấn 'Xem nguồn', 'Dual-Pane' từ trích dẫn, SoT, KB hoặc tìm kiếm Ctrl+K để đối chiếu văn bản gốc."
      />
    );
  }

  if (isLoading) {
    return (
      <div className="space-y-3">
        <Skeleton className="h-12 w-full rounded-xl" />
        <Skeleton className="h-64 w-full rounded-xl" />
      </div>
    );
  }

  if (
    error &&
    isApiError(error) &&
    error.status === 410 &&
    hasApiErrorCode(error, "SOURCE_DELETED")
  ) {
    const details = error.body.details ?? {};
    const displayLabel =
      typeof details.displayLabel === "string"
        ? details.displayLabel
        : null;
    const objectType =
      typeof details.objectType === "string" ? details.objectType : null;
    const tombstoneId =
      typeof details.tombstoneId === "string" ? details.tombstoneId : null;
    const originalObjectId =
      typeof details.originalObjectId === "string"
        ? details.originalObjectId
        : dualPaneSource.sourceId;
    const deletedAt =
      typeof details.deletedAt === "string" ? details.deletedAt : null;

    return (
      <div className="space-y-3 rounded-xl border border-amber-200 bg-amber-50/70 p-4 text-xs">
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-2 font-semibold text-amber-900">
            <AlertTriangle size={16} />
            Nguồn gốc đã bị xóa (410 Tombstone)
          </div>
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={closeDualPane}
          >
            <X size={13} />
            Đóng Dual-Pane
          </Button>
        </div>

        <p className="text-amber-900/90">
          {error.body.message ||
            "Tài nguyên nguồn đã bị xóa hoặc thu hồi, chỉ còn metadata tombstone."}
        </p>

        <dl className="grid grid-cols-1 gap-1.5 rounded-lg border border-amber-200 bg-surface p-3 text-[11px]">
          {displayLabel ? (
            <div>
              <dt className="font-semibold text-muted-foreground">Nhãn gốc:</dt>
              <dd className="text-foreground">{displayLabel}</dd>
            </div>
          ) : null}
          {objectType ? (
            <div>
              <dt className="font-semibold text-muted-foreground">
                Loại đối tượng:
              </dt>
              <dd className="font-mono">{objectType}</dd>
            </div>
          ) : null}
          <div>
            <dt className="font-semibold text-muted-foreground">
              Original ID:
            </dt>
            <dd className="font-mono break-all">{originalObjectId}</dd>
          </div>
          {tombstoneId ? (
            <div>
              <dt className="font-semibold text-muted-foreground">
                Tombstone ID:
              </dt>
              <dd className="font-mono break-all">{tombstoneId}</dd>
            </div>
          ) : null}
          {deletedAt ? (
            <div>
              <dt className="font-semibold text-muted-foreground">
                Thời điểm xóa:
              </dt>
              <dd>{new Date(deletedAt).toLocaleString("vi-VN")}</dd>
            </div>
          ) : null}
        </dl>
      </div>
    );
  }

  if (error) {
    return (
      <AlertBanner
        variant="destructive"
        title="Không thể mở Dual-Pane"
        description={getApiErrorMessage(error)}
        action={
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={closeDualPane}
          >
            Đóng
          </Button>
        }
      />
    );
  }

  if (!source) {
    return null;
  }

  const canonicalContent = normalizeLf(source.content);
  const currentSourceKey = `${source.sourceKind}:${source.sourceId}:${source.sourceRevision}`;
  const activeSelection =
    selectionRange &&
    selectionRange.sourceKey === currentSourceKey &&
    selectionRange.end > selectionRange.start
      ? selectionRange
      : null;

  const updateSelection = () => {
    const el = textareaRef.current;
    if (!el) return;
    const start = el.selectionStart ?? 0;
    const end = el.selectionEnd ?? 0;
    if (end > start) {
      setSelectionRange({
        sourceKey: currentSourceKey,
        start,
        end,
      });
    } else {
      setSelectionRange(null);
    }
  };

  const attachQuoteRange = async (
    start: number,
    end: number,
    target: "main" | "current",
  ) => {
    if (!onAttachQuote) return;
    setAttaching(true);
    try {
      const built = await buildQuoteSelection(canonicalContent, start, end);
      const quoteInput: QuoteInputPayload = {
        quoteRefId: crypto.randomUUID(),
        sourceKind: source.sourceKind,
        sourceId: source.sourceId,
        sourceRevision: source.sourceRevision,
        locator: built.locator,
        contentHashSha256Hex: built.contentHashSha256Hex,
        snapshotText: built.snapshotText,
      };
      onAttachQuote(quoteInput, target);
      setSelectionRange(null);
      toast({
        title:
          target === "main"
            ? "Đã trích dẫn vào Main Stage"
            : "Đã đính kèm trích dẫn vào Chat",
        description: `${source.sourceKind} [${built.locator.charStart}..${built.locator.charEnd}]`,
        variant: "success",
      });
    } catch (err) {
      toast({
        title: "Không thể tạo trích dẫn",
        description:
          err instanceof Error ? err.message : "Vùng chọn không hợp lệ.",
        variant: "destructive",
      });
    } finally {
      setAttaching(false);
    }
  };

  const preferMainTarget = Boolean(
    isInSubBranch || source.sourceKind === "SUB_BRANCH_TURN",
  );

  return (
    <div className="space-y-3">
      <div className="flex flex-wrap items-start justify-between gap-2 rounded-xl border border-border bg-muted/20 p-3 text-xs">
        <div className="min-w-0 flex-1 space-y-1">
          <div className="flex flex-wrap items-center gap-1.5">
            <Badge variant="outline">{source.sourceKind}</Badge>
            <Badge
              variant={
                source.sourceLinkStatus === "AVAILABLE" ? "success" : "warning"
              }
            >
              {source.sourceLinkStatus}
            </Badge>
            {source.recordStatus ? (
              <Badge variant="secondary">{source.recordStatus}</Badge>
            ) : null}
            <span className="font-mono text-[10px] text-muted-foreground">
              rev.{source.sourceRevision}
            </span>
          </div>
          <div className="font-semibold text-foreground">
            {source.title?.trim() ||
              `${source.sourceKind} (${source.sourceId.slice(0, 8)})`}
          </div>
          <div className="text-[11px] text-muted-foreground">
            Cập nhật: {new Date(source.updatedAt).toLocaleString("vi-VN")}
          </div>
        </div>

        <Button
          type="button"
          variant="ghost"
          size="sm"
          onClick={closeDualPane}
        >
          <X size={13} />
          Đóng
        </Button>
      </div>

      {onAttachQuote ? (
        <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-border bg-muted/30 px-3 py-2 text-xs">
          {activeSelection ? (
            <>
              <span className="text-foreground">
                Đã chọn{" "}
                <span className="font-mono font-semibold">
                  {activeSelection.start}..{activeSelection.end}
                </span>{" "}
                ({activeSelection.end - activeSelection.start} ký tự)
              </span>
              <div className="flex flex-wrap items-center gap-1.5">
                {preferMainTarget ? (
                  <>
                    <Button
                      type="button"
                      size="sm"
                      disabled={attaching}
                      onClick={() =>
                        void attachQuoteRange(
                          activeSelection.start,
                          activeSelection.end,
                          "main",
                        )
                      }
                    >
                      <Quote size={12} />
                      {attaching ? "Đang tạo hash..." : "Trích dẫn vào Main"}
                    </Button>
                    {isInSubBranch ? (
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        disabled={attaching}
                        onClick={() =>
                          void attachQuoteRange(
                            activeSelection.start,
                            activeSelection.end,
                            "current",
                          )
                        }
                      >
                        Vào nhánh này
                      </Button>
                    ) : null}
                  </>
                ) : (
                  <Button
                    type="button"
                    size="sm"
                    disabled={attaching}
                    onClick={() =>
                      void attachQuoteRange(
                        activeSelection.start,
                        activeSelection.end,
                        "current",
                      )
                    }
                  >
                    <Quote size={12} />
                    {attaching ? "Đang tạo hash..." : "Trích dẫn vào Chat"}
                  </Button>
                )}
              </div>
            </>
          ) : (
            <>
              <span className="text-muted-foreground">
                {preferMainTarget
                  ? "Bôi đen đoạn cần trích hoặc trích toàn bộ vào Main Stage."
                  : "Bôi đen một đoạn bên dưới để trích dẫn (Dual-Anchor + SHA-256) vào khung Chat."}
              </span>
              <Button
                type="button"
                variant={preferMainTarget ? "default" : "outline"}
                size="sm"
                disabled={attaching || canonicalContent.length === 0}
                onClick={() =>
                  void attachQuoteRange(
                    0,
                    canonicalContent.length,
                    preferMainTarget ? "main" : "current",
                  )
                }
              >
                <Quote size={12} />
                {preferMainTarget ? "Trích toàn bộ vào Main" : "Trích toàn bộ"}
              </Button>
            </>
          )}
        </div>
      ) : null}

      <div className="space-y-1.5">
        <textarea
          ref={textareaRef}
          readOnly
          rows={18}
          value={canonicalContent}
          onSelect={updateSelection}
          onMouseUp={updateSelection}
          onKeyUp={updateSelection}
          aria-label="Nội dung nguồn Dual-Pane"
          className="min-h-[320px] w-full rounded-xl border border-border bg-surface p-3 font-mono text-xs leading-relaxed text-foreground focus:outline-none focus:ring-2 focus:ring-primary/30"
        />
      </div>
    </div>
  );
}
