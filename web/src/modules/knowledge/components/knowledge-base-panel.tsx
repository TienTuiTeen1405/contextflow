"use client";

import { useEffect, useState } from "react";
import { BookMarked, ExternalLink, Search, Sparkles, Trash2 } from "lucide-react";
import {
  AlertBanner,
  EmptyState,
  Skeleton,
  useToast,
} from "@/components/feedback";
import {
  Badge,
  Button,
  Dialog,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Input,
  Select,
} from "@/components/ui";
import { MarkdownContent } from "@/components/ui/markdown-content";
import { getApiErrorMessage } from "@/lib/api/client";
import { cn } from "@/lib/utils";
import { useWorkspaceUi } from "@/store/workspace-ui.store";
import type {
  KnowledgeEmbeddingStatus,
  KnowledgeItemType,
  KnowledgeItemView,
} from "../api/knowledge.api";
import {
  useDeleteKnowledgeItem,
  useKnowledgeItemDetail,
  useKnowledgeItems,
} from "../hooks/use-knowledge-items";
import { parseSotSuggestionFromReply } from "../lib/sot-suggestion";

export interface KnowledgeBasePanelProps {
  userId: string;
  projectId: string;
}

function getKnowledgeTypeLabel(type: KnowledgeItemType): string {
  switch (type) {
    case "MAIN_TURN":
      return "Hội thoại chính";
    case "CONDENSED_CONTEXT_NOTE":
      return "Ghi chú cô đọng";
    case "PROMOTED_QUOTE":
      return "Trích dẫn đã lưu";
    case "SUB_BRANCH_SELECTION":
      return "Nhánh phụ đã gộp";
    default:
      return type;
  }
}

function formatKbContent(content: string): string {
  const withoutSuggestion = parseSotSuggestionFromReply(content).cleanMarkdown;
  const trimmed = withoutSuggestion.trim();
  const legacyMatch = /^User:\s*[\s\S]*?\r?\n+Assistant:\s*([\s\S]*)$/i.exec(
    trimmed,
  );
  if (legacyMatch) {
    return legacyMatch[1].trim();
  }
  return trimmed.replace(/^Assistant:\s*/i, "").trim();
}

function stripMarkdownPreview(content: string): string {
  return formatKbContent(content)
    .replace(/```[^\r\n]*\r?\n?/g, "")
    .replace(/```/g, "")
    .replace(/`([^`]+)`/g, "$1")
    .replace(/\*\*([^*]+)\*\*/g, "$1")
    .replace(/__([^_]+)__/g, "$1")
    .replace(/\*([^*\n]+)\*/g, "$1")
    .replace(/^[ \t]*#{1,6}[ \t]+/gm, "")
    .replace(/\s+/g, " ")
    .trim();
}

function getEmbeddingStatusNotice(
  status: KnowledgeEmbeddingStatus,
): { label: string; className: string } | null {
  if (status === "INDEXED") return null;
  if (status === "PENDING" || status === "IN_PROGRESS" || status === "PARTIAL") {
    return {
      label: "Đang lập chỉ mục tìm kiếm...",
      className: "text-amber-700",
    };
  }
  return {
    label: "Lỗi lập chỉ mục tìm kiếm",
    className: "text-destructive",
  };
}

export function KnowledgeBasePanel({
  userId,
  projectId,
}: KnowledgeBasePanelProps) {
  const { toast } = useToast();
  const openDualPane = useWorkspaceUi((state) => state.openDualPane);

  const [itemTypeFilter, setItemTypeFilter] = useState<string>("");
  const [searchQuery, setSearchQuery] = useState("");
  const [debouncedSearchQuery, setDebouncedSearchQuery] = useState("");
  const [selectedItemId, setSelectedItemId] = useState<string | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<KnowledgeItemView | null>(
    null,
  );

  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedSearchQuery(searchQuery);
    }, 200);
    return () => clearTimeout(timer);
  }, [searchQuery]);

  const {
    data: listData,
    isLoading,
    error,
  } = useKnowledgeItems(userId, projectId, {
    itemType: itemTypeFilter
      ? (itemTypeFilter as KnowledgeItemType)
      : undefined,
    query: debouncedSearchQuery.trim() || undefined,
  });

  const {
    data: detail,
    isLoading: detailLoading,
    error: detailError,
  } = useKnowledgeItemDetail(userId, projectId, selectedItemId);

  const deleteMutation = useDeleteKnowledgeItem(userId, projectId);
  const items = listData?.items ?? [];

  return (
    <div className="space-y-3">
      <div className="flex items-center gap-1.5 rounded-xl border border-border/70 bg-muted/20 px-3 py-2 text-xs font-medium text-foreground">
        <Sparkles size={13} className="shrink-0 text-primary" aria-hidden="true" />
        <span>AI hệ thống tự động cô đọng tri thức dự án</span>
      </div>

      <div className="grid gap-2 sm:grid-cols-12">
        <div className="sm:col-span-5">
          <Select
            value={itemTypeFilter}
            onChange={(event) => setItemTypeFilter(event.target.value)}
            aria-label="Lọc loại Knowledge Item"
          >
            <option value="">Tất cả tri thức</option>
            <option value="MAIN_TURN">Hội thoại chính</option>
            <option value="CONDENSED_CONTEXT_NOTE">Ghi chú cô đọng</option>
            <option value="PROMOTED_QUOTE">Trích dẫn đã lưu</option>
            <option value="SUB_BRANCH_SELECTION">Nhánh phụ đã gộp</option>
          </Select>
        </div>
        <div className="relative sm:col-span-7">
          <Search
            size={14}
            className="pointer-events-none absolute top-3 left-3 text-muted-foreground"
          />
          <Input
            value={searchQuery}
            onChange={(event) => setSearchQuery(event.target.value)}
            placeholder="Tìm trong Knowledge Base..."
            className="pl-8"
          />
        </div>
      </div>

      {isLoading ? (
        <div className="space-y-2">
          <Skeleton className="h-24 w-full rounded-xl" />
          <Skeleton className="h-24 w-full rounded-xl" />
        </div>
      ) : error ? (
        <AlertBanner
          variant="destructive"
          title="Không thể tải Knowledge Base"
          description={getApiErrorMessage(error)}
        />
      ) : items.length === 0 ? (
        <EmptyState
          icon={<BookMarked size={20} />}
          title="Chưa có mục Knowledge Base"
          description="AI hệ thống sẽ tự động cô đọng tri thức từ các lượt trao đổi trên Main Stage hoặc ghi chú bạn đã lưu vào KB."
        />
      ) : (
        <div className="space-y-2.5">
          {items.map((item) => {
            const isSelected = selectedItemId === item.id;
            const previewText = stripMarkdownPreview(item.content);
            const embeddingNotice =
              isSelected && detail
                ? getEmbeddingStatusNotice(detail.embeddingSummary.embeddingStatus)
                : null;

            return (
              <div
                key={item.id}
                className={cn(
                  "space-y-2.5 rounded-xl border p-3.5 text-xs shadow-2xs transition-colors",
                  isSelected
                    ? "border-primary/40 bg-primary/[0.03]"
                    : "border-border bg-surface hover:bg-muted/20",
                )}
              >
                <button
                  type="button"
                  onClick={() =>
                    setSelectedItemId(isSelected ? null : item.id)
                  }
                  className="w-full cursor-pointer space-y-1.5 text-left"
                >
                  <div className="flex flex-wrap items-center gap-1.5">
                    <Badge variant="secondary">
                      {getKnowledgeTypeLabel(item.itemType)}
                    </Badge>
                    {item.sourceLinkStatus !== "AVAILABLE" ? (
                      <Badge variant="warning">Mất nguồn gốc</Badge>
                    ) : null}
                  </div>
                  <h4 className="text-sm font-semibold leading-snug text-foreground">
                    {item.title?.trim() || "Ghi chú tri thức"}
                  </h4>
                  {!isSelected ? (
                    <p className="line-clamp-3 text-[13px] leading-relaxed text-muted-foreground">
                      {previewText}
                    </p>
                  ) : null}
                </button>

                {isSelected ? (
                  <div className="space-y-2 rounded-lg border border-border/70 bg-muted/20 p-3">
                    {detailLoading ? (
                      <Skeleton className="h-20 w-full rounded-lg" />
                    ) : detailError ? (
                      <AlertBanner
                        variant="destructive"
                        description={getApiErrorMessage(detailError)}
                      />
                    ) : detail ? (
                      <>
                        <div className="max-h-60 overflow-y-auto text-[13px] leading-relaxed text-foreground">
                          <MarkdownContent
                            content={formatKbContent(detail.content)}
                          />
                        </div>
                        {embeddingNotice ? (
                          <p
                            className={cn(
                              "text-[11px] font-medium",
                              embeddingNotice.className,
                            )}
                          >
                            {embeddingNotice.label}
                          </p>
                        ) : null}
                      </>
                    ) : null}
                  </div>
                ) : null}

                {item.sourceTombstoneLabel ? (
                  <p className="text-[11px] text-amber-700">
                    Nguồn gốc: {item.sourceTombstoneLabel}
                  </p>
                ) : null}

                <div className="flex flex-wrap items-center justify-between gap-2 border-t border-border/70 pt-2">
                  <span className="text-[11px] text-muted-foreground">
                    {new Date(item.updatedAt).toLocaleString("vi-VN")}
                  </span>
                  <div className="flex items-center gap-1">
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      onClick={() =>
                        setSelectedItemId(isSelected ? null : item.id)
                      }
                      className="h-7 px-2 text-xs text-muted-foreground hover:text-foreground"
                    >
                      {isSelected ? "Thu gọn" : "Xem thêm"}
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      onClick={() => openDualPane("KB_ITEM", item.id)}
                      className="h-7 px-2 text-xs text-muted-foreground hover:text-foreground"
                    >
                      <ExternalLink size={12} />
                      Xem nguồn
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon"
                      aria-label={`Xóa ${item.title ?? item.id}`}
                      onClick={() => setDeleteTarget(item)}
                      className="h-7 w-7 text-muted-foreground hover:text-destructive"
                    >
                      <Trash2 size={13} />
                    </Button>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      <Dialog
        open={Boolean(deleteTarget)}
        onOpenChange={(nextOpen) => {
          if (!nextOpen) setDeleteTarget(null);
        }}
      >
        <DialogHeader>
          <DialogTitle>Xóa Knowledge Item khỏi KB</DialogTitle>
          <DialogDescription>
            Mục{" "}
            <strong>
              {deleteTarget?.title?.trim() || deleteTarget?.id.slice(0, 8)}
            </strong>{" "}
            sẽ bị soft-delete và loại khỏi kết quả tìm kiếm RAG.
          </DialogDescription>
        </DialogHeader>
        <DialogFooter>
          <Button
            type="button"
            variant="outline"
            onClick={() => setDeleteTarget(null)}
            disabled={deleteMutation.isPending}
          >
            Hủy
          </Button>
          <Button
            type="button"
            variant="destructive"
            disabled={deleteMutation.isPending || !deleteTarget}
            onClick={() => {
              if (!deleteTarget) return;
              deleteMutation.mutate(deleteTarget.id, {
                onSuccess: () => {
                  if (selectedItemId === deleteTarget.id) {
                    setSelectedItemId(null);
                  }
                  setDeleteTarget(null);
                  toast({
                    title: "Đã xóa Knowledge Item",
                    variant: "success",
                  });
                },
                onError: (err) => {
                  toast({
                    title: "Không thể xóa Knowledge Item",
                    description: getApiErrorMessage(err),
                    variant: "destructive",
                  });
                },
              });
            }}
          >
            {deleteMutation.isPending ? "Đang xóa..." : "Xác nhận xóa"}
          </Button>
        </DialogFooter>
      </Dialog>
    </div>
  );
}
