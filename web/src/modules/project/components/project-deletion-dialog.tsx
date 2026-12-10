"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState, type FormEvent } from "react";
import { AlertBanner, Skeleton, useToast } from "@/components/feedback";
import {
  Button,
  Dialog,
  DialogBody,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Input,
} from "@/components/ui";
import { getApiErrorMessage, hasApiErrorCode } from "@/lib/api/client";
import { clearProjectQueries } from "@/lib/api/query-keys";
import { useIdempotencyKey } from "@/lib/api/use-idempotency-key";
import { deletionApi } from "../api/deletion.api";
import { useProjectDeletionPreview } from "../hooks/use-deletion";

const metrics = [
  ["conversationCount", "Hội thoại"],
  ["mainStageCount", "Main Stage"],
  ["subBranchCount", "Nhánh phụ"],
  ["turnCount", "Lượt trao đổi"],
  ["activeKnowledgeItemCount", "Mục tri thức"],
  ["sotDecisionCount", "Quyết định SoT"],
  ["exportJobCount", "Tác vụ xuất dữ liệu"],
] as const;

export function ProjectDeletionDialog({
  userId,
  projectId,
  onClose,
  onDeleted,
}: {
  userId: string;
  projectId: string;
  onClose: () => void;
  onDeleted?: () => void;
}) {
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const preview = useProjectDeletionPreview(userId, projectId);
  const idempotency = useIdempotencyKey();
  const [name, setName] = useState("");
  const clearProject = async () => {
    await queryClient.cancelQueries({
      queryKey: ["user", userId, "project", projectId],
    });
    clearProjectQueries(queryClient, userId, projectId);
    void queryClient.invalidateQueries({
      queryKey: ["user", userId, "projects"],
    });
  };
  const deletion = useMutation({
    mutationFn: () =>
      deletionApi(projectId).deleteProject(
        name,
        idempotency.forRequest(projectId, name),
      ),
    onSuccess: async () => {
      await clearProject();
      toast({ title: "Đã tiếp nhận yêu cầu xóa project", variant: "success" });
      onClose();
      onDeleted?.();
    },
    onError: (error) => {
      if (hasApiErrorCode(error, "PROJECT_DELETING")) {
        void clearProject();
        onClose();
        onDeleted?.();
      }
    },
  });
  const canDelete = Boolean(
    preview.data &&
      !preview.isFetching &&
      !preview.error &&
      name === preview.data.projectName,
  );
  const submit = (event: FormEvent) => {
    event.preventDefault();
    if (canDelete && !deletion.isPending) deletion.mutate();
  };

  return (
    <Dialog
      open
      onOpenChange={(open) => {
        if (!open && !deletion.isPending) onClose();
      }}
      className="max-h-[90dvh] overflow-y-auto"
    >
      <DialogHeader>
        <DialogTitle>Xóa project</DialogTitle>
        <DialogDescription>
          Dữ liệu thuộc project sẽ bị xóa và không thể khôi phục.
        </DialogDescription>
      </DialogHeader>
      <form onSubmit={submit}>
        <DialogBody className="space-y-4">
          {preview.isLoading && <Skeleton className="h-32" />}
          {(preview.error || deletion.error) && (
            <AlertBanner
              variant="destructive"
              title="Không thể xóa project"
              description={getApiErrorMessage(preview.error ?? deletion.error)}
            />
          )}
          {preview.error && (
            <Button
              type="button"
              variant="outline"
              onClick={() => void preview.refetch()}
            >
              Tải lại bản xem trước
            </Button>
          )}
          {preview.data && (
            <>
              <dl className="grid grid-cols-2 gap-2 text-sm sm:grid-cols-3">
                {metrics.map(([key, label]) => (
                  <div
                    key={key}
                    className="rounded-lg border border-border p-2"
                  >
                    <dt className="text-muted-foreground">{label}</dt>
                    <dd className="font-semibold">
                      {preview.data[key].toLocaleString("vi-VN")}
                    </dd>
                  </div>
                ))}
              </dl>
              <label className="block space-y-2 text-sm">
                <span>
                  Nhập đúng tên project{" "}
                  <strong className="wrap-anywhere">
                    {preview.data.projectName}
                  </strong>{" "}
                  để xác nhận
                </span>
                <Input
                  value={name}
                  onChange={(event) => setName(event.target.value)}
                  required
                  autoComplete="off"
                />
              </label>
            </>
          )}
        </DialogBody>
        <DialogFooter>
          <Button
            type="button"
            variant="outline"
            onClick={onClose}
            disabled={deletion.isPending}
          >
            Đóng
          </Button>
          <Button
            type="submit"
            variant="destructive"
            disabled={!canDelete || deletion.isPending}
          >
            {deletion.isPending ? "Đang gửi…" : "Xác nhận xóa"}
          </Button>
        </DialogFooter>
      </form>
    </Dialog>
  );
}
