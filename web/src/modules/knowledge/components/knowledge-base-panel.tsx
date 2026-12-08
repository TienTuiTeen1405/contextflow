"use client";

import { useEffect, useState } from "react";
import { BookMarked, ExternalLink, Search, Trash2 } from "lucide-react";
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

export interface KnowledgeBasePanelProps {
  userId: string;
  projectId: string;
}

function getEmbeddingBadgeVariant(
  status: KnowledgeEmbeddingStatus,
): "success" | "warning" | "destructive" | "secondary" {
  if (status === "INDEXED") return "success";
  if (status === "PENDING" || status === "IN_PROGRESS" || status === "PARTIAL") {
    return "warning";
  }
  if (
    status === "FAILED" ||
    status === "CONFIGURATION_BLOCKED" ||
    status === "HARD_QUOTA_BLOCKED"
  ) {
    return "destructive";
  }
  return "secondary";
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
      <div className="grid gap-2 sm:grid-cols-12">
        <div className="sm:col-span-5">
          <Select
            value={itemTypeFilter}
            onChange={(event) => setItemTypeFilter(event.target.value)}
            aria-label="Lọc loại Knowledge Item"
          >
            <option value="">Tất cả loại KB</option>
            <option value="MAIN_TURN">MAIN_TURN</option>
            <option value="SUB_BRANCH_SELECTION">SUB_BRANCH_SELECTION</option>
            <option value="CONDENSED_CONTEXT_NOTE">
              CONDENSED_CONTEXT_NOTE
            </option>
            <option value="PROMOTED_QUOTE">PROMOTED_QUOTE</option>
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
          title="Chưa có Knowledge Item"
          description="Khi bạn trả lời chat hoặc dùng 'Lưu vào KB' từ một trích dẫn, tri thức sẽ xuất hiện tại đây."
        />
      ) : (
        <div className="space-y-2.5">
          {items.map((item) => {
            const isSelected = selectedItemId === item.id;
            const snippet =
              item.content.length > 140
                ? `${item.content.slice(0, 140)}...`
                : item.content;

            return (
              <div
                key={item.id}
                className={cn(
                  "space-y-2 rounded-xl border p-3 text-xs transition-colors",
                  isSelected
                    ? "border-primary bg-primary/5"
                    : "border-border bg-surface hover:bg-muted/30",
                )}
              >
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <button
                    type="button"
                    onClick={() =>
                      setSelectedItemId(isSelected ? null : item.id)
                    }
                    className="min-w-0 flex-1 cursor-pointer text-left"
                  >
                    <div className="flex flex-wrap items-center gap-1.5">
                      <Badge variant="outline" className="text-[10px]">
                        {item.itemType}
                      </Badge>
                      <Badge
                        variant={
                          item.sourceLinkStatus === "AVAILABLE"
                            ? "success"
                            : "warning"
                        }
                      >
                        {item.sourceLinkStatus}
                      </Badge>
                      <span className="font-mono text-[10px] text-muted-foreground">
                        rev.{item.sourceRevision}
                      </span>
                    </div>
                    <div className="mt-1 font-semibold text-foreground">
                      {item.title?.trim() || `KB Item (${item.id.slice(0, 8)})`}
                    </div>
                    <p className="mt-1 whitespace-pre-wrap text-muted-foreground">
                      {snippet}
                    </p>
                  </button>
                </div>

                {item.sourceTombstoneLabel ? (
                  <p className="text-[11px] text-amber-700">
                    Nguồn gốc: {item.sourceTombstoneLabel}
                  </p>
                ) : null}

                <div className="flex flex-wrap items-center justify-between gap-2 border-t border-border pt-2">
                  <span className="text-[11px] text-muted-foreground">
                    {new Date(item.updatedAt).toLocaleString("vi-VN")}
                  </span>
                  <div className="flex items-center gap-1">
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      onClick={() => openDualPane("KB_ITEM", item.id)}
                    >
                      <ExternalLink size={12} />
                      Dual-Pane
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      onClick={() =>
                        setSelectedItemId(isSelected ? null : item.id)
                      }
                    >
                      {isSelected ? "Thu gọn" : "Chi tiết"}
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon"
                      aria-label={`Xóa ${item.title ?? item.id}`}
                      onClick={() => setDeleteTarget(item)}
                    >
                      <Trash2 size={13} />
                    </Button>
                  </div>
                </div>

                {isSelected ? (
                  <div className="space-y-2 rounded-lg border border-border bg-muted/30 p-2.5">
                    {detailLoading ? (
                      <Skeleton className="h-20 w-full rounded-lg" />
                    ) : detailError ? (
                      <AlertBanner
                        variant="destructive"
                        description={getApiErrorMessage(detailError)}
                      />
                    ) : detail ? (
                      <>
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <span className="font-semibold text-foreground">
                            Embedding Indexing
                          </span>
                          <Badge
                            variant={getEmbeddingBadgeVariant(
                              detail.embeddingSummary.embeddingStatus,
                            )}
                          >
                            {detail.embeddingSummary.embeddingStatus}
                          </Badge>
                        </div>
                        <div className="flex flex-wrap gap-3 text-[11px] text-muted-foreground">
                          <span>
                            Chunks: {detail.embeddingSummary.embeddedChunks}/
                            {detail.embeddingSummary.totalChunks}
                          </span>
                          <span>
                            Pending: {detail.embeddingSummary.pendingChunks}
                          </span>
                          <span>
                            Failed/Blocked:{" "}
                            {detail.embeddingSummary.failedOrBlockedChunks}
                          </span>
                        </div>
                        {detail.embeddingSummary.lastErrorCode ? (
                          <p className="font-mono text-[11px] text-red-700">
                            Last error: {detail.embeddingSummary.lastErrorCode}
                          </p>
                        ) : null}
                        <div className="max-h-48 overflow-y-auto rounded border border-border bg-surface p-2 text-xs whitespace-pre-wrap text-foreground">
                          {detail.content}
                        </div>
                      </>
                    ) : null}
                  </div>
                ) : null}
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
