"use client";

import { AlertTriangle, SplitSquareHorizontal, X } from "lucide-react";
import { AlertBanner, EmptyState, Skeleton } from "@/components/feedback";
import { Badge, Button } from "@/components/ui";
import {
  getApiErrorMessage,
  hasApiErrorCode,
  isApiError,
} from "@/lib/api/client";
import { normalizeLf } from "@/lib/quote";
import { useWorkspaceUi } from "@/store/workspace-ui.store";
import { useDualPaneSource } from "../hooks/use-navigation";

export interface DualPaneViewerProps {
  userId: string;
  projectId: string;
}

export function DualPaneViewer({ userId, projectId }: DualPaneViewerProps) {
  const dualPaneSource = useWorkspaceUi((state) => state.dualPaneSource);
  const closeDualPane = useWorkspaceUi((state) => state.closeDualPane);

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
            {source.title?.trim() || `${source.sourceKind} (${source.sourceId.slice(0, 8)})`}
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

      <div className="space-y-1.5">
        <textarea
          readOnly
          rows={14}
          value={canonicalContent}
          aria-label="Nội dung nguồn Dual-Pane"
          className="w-full rounded-xl border border-border bg-surface p-3 font-mono text-xs leading-relaxed text-foreground focus:outline-none focus:ring-2 focus:ring-primary/30"
        />
      </div>
    </div>
  );
}
