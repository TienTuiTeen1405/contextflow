"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useCallback, useEffect, useRef, useState } from "react";
import { AlertBanner, useToast } from "@/components/feedback";
import {
  Badge,
  Button,
  Dialog,
  DialogBody,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Input,
  Textarea,
} from "@/components/ui";
import {
  getApiErrorMessage,
  hasApiErrorCode,
  isApiError,
} from "@/lib/api/client";
import { clearProjectQueries, queryKeys } from "@/lib/api/query-keys";
import { useIdempotencyKey } from "@/lib/api/use-idempotency-key";
import {
  deletionApi,
  type DeletionKnowledgeUnit,
  type DeletionSession,
  type DeletionStage,
} from "@/modules/project/api/deletion.api";
import { useDeletionSession } from "@/modules/project/hooks/use-deletion";
import type { DeletionSessionRef } from "../hooks/use-deletion-sessions";

export interface DeletionTarget {
  conversationId: string;
  stageId?: string;
  title?: string;
  sessionId?: string;
}

const stageLabels: Record<DeletionStage["stageStatus"], string> = {
  PENDING: "Đang chờ",
  PROCESSING: "Đang cô đọng",
  REVIEW_REQUIRED: "Chờ duyệt",
  SAVED: "Đã lưu vào KB",
  FAILED: "Cô đọng thất bại",
  SKIPPED: "Đã bỏ qua",
};

const terminalMessages = {
  COMPLETED: "Đã xóa dữ liệu hội thoại",
  CANCELLED: "Đã hủy phiên xóa",
  ABORTED: "Phiên xóa đã dừng",
} satisfies Partial<Record<DeletionSession["status"], string>>;

function isTerminal(
  status: DeletionSession["status"] | undefined,
): status is keyof typeof terminalMessages {
  return status !== undefined && Object.hasOwn(terminalMessages, status);
}

function StageReview({
  stage,
  mutable,
  pending,
  onConfirm,
  onSkip,
  onRetry,
}: {
  stage: DeletionStage;
  mutable: boolean;
  pending: boolean;
  onConfirm: (units: DeletionKnowledgeUnit[]) => void;
  onSkip: () => void;
  onRetry: () => void;
}) {
  const [units, setUnits] = useState(() =>
    stage.draftUnits.map((unit, index) => ({ ...unit, index })),
  );
  const [skip, setSkip] = useState(false);
  const update = (index: number, changes: Partial<DeletionKnowledgeUnit>) => {
    setUnits((previous) =>
      previous.map((unit) =>
        unit.index === index ? { ...unit, ...changes } : unit,
      ),
    );
  };
  const canSave =
    units.length > 0 &&
    units.every((unit) => unit.title.trim() && unit.content.trim());
  const resolved =
    stage.stageStatus === "SAVED" || stage.stageStatus === "SKIPPED";

  return (
    <section className="space-y-3 rounded-xl border border-border p-3">
      <header className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="wrap-anywhere text-sm font-semibold">
          #{stage.stageOrder} · {stage.stageTitle}
        </h3>
        <Badge
          variant={stage.stageStatus === "FAILED" ? "destructive" : "secondary"}
        >
          {stageLabels[stage.stageStatus]}
        </Badge>
      </header>
      {stage.errorCode && (
        <p className="text-sm text-muted-foreground">{stage.errorCode}</p>
      )}
      {mutable && (
        <fieldset disabled={pending} className="min-w-0 space-y-3">
          {stage.stageStatus === "REVIEW_REQUIRED" && (
            <>
              {units.map(({ index, title, content }) => (
                <div
                  key={index}
                  className="space-y-2 rounded-lg border border-border p-3"
                >
                  <label className="block space-y-1 text-sm">
                    <span>Tiêu đề mục {index + 1}</span>
                    <Input
                      value={title}
                      maxLength={200}
                      onChange={(event) =>
                        update(index, { title: event.target.value })
                      }
                    />
                  </label>
                  <label className="block space-y-1 text-sm">
                    <span>Nội dung</span>
                    <Textarea
                      value={content}
                      rows={3}
                      onChange={(event) =>
                        update(index, { content: event.target.value })
                      }
                    />
                  </label>
                  <Button
                    variant="ghost"
                    size="sm"
                    onClick={() =>
                      setUnits((previous) =>
                        previous.filter((unit) => unit.index !== index),
                      )
                    }
                  >
                    Bỏ mục này
                  </Button>
                </div>
              ))}
              <Button
                size="sm"
                disabled={!canSave}
                onClick={() =>
                  onConfirm(
                    units.map(({ title, content }) => ({
                      title: title.trim(),
                      content: content.trim(),
                    })),
                  )
                }
              >
                Duyệt và lưu vào KB
              </Button>
            </>
          )}
          {stage.stageStatus === "FAILED" && (
            <Button size="sm" variant="outline" onClick={onRetry}>
              Thử lại cô đọng
            </Button>
          )}
          {!resolved && (
            <div className="space-y-2 border-t border-border pt-2">
              <label className="flex min-h-11 items-center gap-2 text-sm">
                <input
                  type="checkbox"
                  checked={skip}
                  onChange={(event) => setSkip(event.target.checked)}
                />
                Tôi chấp nhận xóa Stage này mà chưa lưu bản cô đọng vào KB.
              </label>
              <Button
                size="sm"
                variant="outline"
                disabled={!skip}
                onClick={onSkip}
              >
                Bỏ qua cô đọng
              </Button>
            </div>
          )}
        </fieldset>
      )}
    </section>
  );
}

export function DeletionSessionDialog({
  userId,
  projectId,
  target,
  onClose,
  onStarted,
  onFinished,
}: {
  userId: string;
  projectId: string;
  target: DeletionTarget;
  onClose: () => void;
  onStarted: (ref: DeletionSessionRef) => void;
  onFinished: (sessionId: string) => void;
}) {
  const api = deletionApi(projectId);
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const idempotency = useIdempotencyKey();
  const [sessionId, setSessionId] = useState(target.sessionId);
  const [confirm, setConfirm] = useState(false);
  const session = useDeletionSession(userId, projectId, sessionId);
  const status = session.data?.status;
  const terminal = isTerminal(status);
  const missing = isApiError(session.error) && session.error.status === 404;
  const reconciledSession = useRef<string>(undefined);
  const refreshWorkspace = useCallback(() => {
    const projectKey = queryKeys.project(userId, projectId);
    return queryClient.invalidateQueries({
      predicate: (query) =>
        projectKey.every((part, index) => query.queryKey[index] === part) &&
        query.queryKey[projectKey.length] !== "deletion-session",
    });
  }, [projectId, queryClient, userId]);

  useEffect(() => {
    if (
      !sessionId ||
      !terminal ||
      reconciledSession.current === sessionId
    )
      return;
    reconciledSession.current = sessionId;
    void refreshWorkspace();
  }, [refreshWorkspace, sessionId, terminal]);

  const mutation = useMutation({
    mutationFn: (request: () => Promise<DeletionSession>) => request(),
    onMutate: () =>
      queryClient.cancelQueries({
        queryKey: queryKeys.deletionSession(userId, projectId, sessionId ?? ""),
      }),
    onSuccess: async (updated) => {
      if (isTerminal(updated.status))
        reconciledSession.current = updated.sessionId;
      queryClient.setQueryData(
        queryKeys.deletionSession(userId, projectId, updated.sessionId),
        updated,
      );
      if (!sessionId) {
        setSessionId(updated.sessionId);
        onStarted({
          sessionId: updated.sessionId,
          conversationId: target.conversationId,
          stageId: target.stageId,
        });
      }
      await refreshWorkspace();
      if (isTerminal(updated.status)) {
        toast({
          title: terminalMessages[updated.status],
          variant: updated.status === "ABORTED" ? "warning" : "success",
        });
        onFinished(updated.sessionId);
      }
    },
    onError: (error) => {
      if (hasApiErrorCode(error, "PROJECT_DELETING")) {
        clearProjectQueries(queryClient, userId, projectId);
      } else if (sessionId) {
        void session.refetch();
      }
    },
  });
  const mutable =
    !missing && (status === "PREPARING" || status === "READY_FOR_CONFIRM");
  const pending = mutation.isPending;
  const error = mutation.error ?? session.error;
  const handleDismiss = () => {
    if (pending) return;
    if (sessionId && (terminal || missing)) onFinished(sessionId);
    else onClose();
  };

  return (
    <Dialog
      open
      onOpenChange={(open) => {
        if (!open) handleDismiss();
      }}
      className="max-h-[90dvh] max-w-2xl overflow-y-auto"
    >
      <DialogHeader>
        <DialogTitle>
          {target.stageId ? "Xóa Main Stage" : "Xóa hội thoại"}
        </DialogTitle>
        {target.title && <DialogDescription>{target.title}</DialogDescription>}
      </DialogHeader>
      <DialogBody className="space-y-4">
        {error && (
          <AlertBanner
            variant="destructive"
            title="Không thể xử lý phiên xóa"
            description={getApiErrorMessage(error)}
          />
        )}
        {!sessionId && (
          <AlertBanner
            variant="warning"
            title="Chuẩn bị lưu tri thức trước khi xóa"
            description="Bắt đầu sẽ khóa phạm vi và dừng chat đang chạy. Bạn có thể duyệt hoặc bỏ qua bản cô đọng trước khi xác nhận xóa."
          />
        )}
        {session.isLoading && (
          <p role="status" className="text-sm">
            Đang tải phiên xóa…
          </p>
        )}
        {session.error && !missing && (
          <Button variant="outline" onClick={() => void session.refetch()}>
            Tải lại trạng thái
          </Button>
        )}
        {sessionId &&
          session.data?.stages.map((stage) => (
            <StageReview
              key={`${stage.stageId}:${stage.stageStatus}:${stage.condensationJobId ?? ""}`}
              stage={stage}
              mutable={mutable}
              pending={pending}
              onConfirm={(units) =>
                mutation.mutate(() =>
                  api.confirm(sessionId, stage.stageId, units),
                )
              }
              onRetry={() =>
                mutation.mutate(() => api.retry(sessionId, stage.stageId))
              }
              onSkip={() =>
                mutation.mutate(() => api.skip(sessionId, stage.stageId))
              }
            />
          ))}
        {status === "EXECUTING" && (
          <p role="status" className="text-sm">
            Đang thực thi xóa…
          </p>
        )}
        {terminal && (
          <p role="status" className="text-sm">
            {status === "COMPLETED"
              ? "Đã xóa dữ liệu."
              : "Phiên xóa đã kết thúc."}
          </p>
        )}
        {session.data?.canExecute && mutable && (
          <label className="flex min-h-11 items-center gap-2 text-sm">
            <input
              type="checkbox"
              checked={confirm}
              onChange={(event) => setConfirm(event.target.checked)}
            />
            Tôi xác nhận xóa vĩnh viễn nguồn hội thoại đã chọn.
          </label>
        )}
      </DialogBody>
      <DialogFooter className="flex-wrap">
        <Button variant="outline" disabled={pending} onClick={handleDismiss}>
          Đóng
        </Button>
        {!sessionId && (
          <Button
            disabled={pending}
            onClick={() =>
              mutation.mutate(() =>
                api.start(target.conversationId, target.stageId),
              )
            }
          >
            {pending ? "Đang bắt đầu…" : "Bắt đầu phiên xóa"}
          </Button>
        )}
        {sessionId && mutable && (
          <>
            <Button
              variant="outline"
              disabled={pending}
              onClick={() => mutation.mutate(() => api.cancel(sessionId))}
            >
              Hủy phiên xóa
            </Button>
            <Button
              variant="destructive"
              disabled={pending || !confirm || !session.data?.canExecute}
              onClick={() =>
                mutation.mutate(() =>
                  api.execute(
                    sessionId,
                    idempotency.forRequest("execute", sessionId),
                  ),
                )
              }
            >
              {pending ? "Đang xử lý…" : "Xác nhận xóa"}
            </Button>
          </>
        )}
      </DialogFooter>
    </Dialog>
  );
}
