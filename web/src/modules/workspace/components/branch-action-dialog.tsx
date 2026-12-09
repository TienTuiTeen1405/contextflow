"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState, type FormEvent } from "react";
import { AlertBanner, useToast } from "@/components/feedback";
import {
  Button,
  Dialog,
  DialogBody,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Input,
  Select,
  Textarea,
} from "@/components/ui";
import { getApiErrorMessage } from "@/lib/api/client";
import { queryKeys } from "@/lib/api/query-keys";
import { useIdempotencyKey } from "@/lib/api/use-idempotency-key";
import {
  branchApi,
  type RetroactiveSelection,
  type SubBranchOutline,
} from "../api/branch.api";
import type { Turn } from "../api/chat.api";
import { useCondenseJob } from "../hooks/use-branches";
import { TurnSelection } from "./turn-selection";

export type BranchAction =
  | { kind: "create" | "retroactive" | "deleteTurn"; turn: Turn }
  | {
      kind:
        | "edit"
        | "delete"
        | "merge"
        | "condense"
        | "rollover"
        | "macro-fork";
    };

const titles = {
  create: "Tạo nhánh phụ",
  edit: "Chỉnh sửa nhánh phụ",
  delete: "Xóa nhánh phụ",
  deleteTurn: "Xóa lượt trao đổi",
  merge: "Lưu lượt đã chọn vào KB",
  condense: "Cô đọng vào KB",
  retroactive: "Tách nhánh hồi tố",
  rollover: "Chuyển sang Main Stage mới",
  "macro-fork": "Tạo Main Stage song song",
};

export function BranchActionDialog({
  action,
  userId,
  projectId,
  conversationId,
  stageId,
  branch,
  turns,
  onClose,
  onSelectBranch,
  onSelectStage,
}: {
  action: BranchAction;
  userId: string;
  projectId: string;
  conversationId: string;
  stageId: string;
  branch?: SubBranchOutline;
  turns: Turn[];
  onClose: () => void;
  onSelectBranch: (branch?: SubBranchOutline) => void;
  onSelectStage: (stageId: string) => void;
}) {
  const { kind } = action;
  const api = branchApi(projectId, conversationId, stageId);
  const queryClient = useQueryClient();
  const { toast } = useToast();
  const idempotency = useIdempotencyKey();
  const [title, setTitle] = useState(
    kind === "edit" ? (branch?.title ?? "") : "",
  );
  const [status, setStatus] = useState<"" | "ACTIVE" | "ARCHIVED">("");
  const [selected, setSelected] = useState<string[]>([]);
  const [mode, setMode] = useState<"ALL" | "CHERRY_PICK">("ALL");
  const [preview, setPreview] = useState<RetroactiveSelection>();
  const [jobId, setJobId] = useState<string>();
  const [draft, setDraft] = useState<string>();
  const job = useCondenseJob(
    userId,
    projectId,
    conversationId,
    stageId,
    branch?.id ?? "",
    jobId,
  );
  const review = job.data?.status === "REVIEW_REQUIRED";
  const draftText = draft ?? job.data?.draft ?? "";
  const archivedBranch = kind === "edit" && branch?.status === "ARCHIVED";
  const titleChanged = !archivedBranch && title.trim() !== branch?.title;
  const needsTitle =
    kind === "create" || kind === "edit" || kind === "retroactive";
  const needsSelection =
    kind === "merge" ||
    kind === "retroactive" ||
    (kind === "condense" && mode === "CHERRY_PICK");
  const validEdit =
    kind !== "edit" ||
    (archivedBranch ? status === "ACTIVE" : Boolean(status || titleChanged));
  const selectable =
    kind === "retroactive" && "turn" in action
      ? turns.filter((turn) => turn.sequenceNo > action.turn.sequenceNo)
      : turns;
  const scope = [userId, projectId, conversationId] as const;

  const mutation = useMutation({
    mutationFn: async () => {
      let nextBranch: SubBranchOutline | undefined;
      let nextStage: string | undefined;
      const branchId = branch?.id ?? "";
      const cleanTitle = title.trim();
      switch (kind) {
        case "create":
          nextBranch = await api.create({
            anchorTurnId: action.turn.id,
            title: cleanTitle,
          });
          break;
        case "edit":
          nextBranch = await api.patch(branchId, {
            ...(titleChanged ? { title: cleanTitle } : {}),
            ...(status ? { status } : {}),
          });
          break;
        case "delete":
          await api.remove(branchId, idempotency.forRequest(kind, branchId));
          break;
        case "deleteTurn":
          await api.removeTurn(
            branchId,
            action.turn.id,
            idempotency.forRequest(kind, action.turn.id),
          );
          break;
        case "merge":
          await api.merge(branchId, { turnIds: selected });
          break;
        case "condense":
          if (!jobId) {
            const body =
              mode === "ALL" ? { mode } : { mode, turnIds: selected };
            const accepted = await api.startCondense(
              branchId,
              body,
              idempotency.forRequest(kind, body),
            );
            setJobId(accepted.jobId);
            idempotency.clear();
            return;
          }
          await api.confirmCondense(branchId, jobId, {
            content: draftText.trim(),
          });
          break;
        case "retroactive":
          if (!preview) {
            setPreview(
              await api.previewRetroactive({
                title: cleanTitle,
                anchorTurnId: action.turn.id,
                turnIds: selected,
              }),
            );
            return;
          }
          nextBranch = await api.applyRetroactive(
            preview,
            idempotency.forRequest(kind, preview),
          );
          break;
        case "rollover":
        case "macro-fork":
          nextStage = (
            await api.createStage(kind, cleanTitle ? { title: cleanTitle } : {})
          ).id;
          break;
      }
      await Promise.all([
        queryClient.invalidateQueries({
          queryKey: queryKeys.outline(...scope),
        }),
        queryClient.invalidateQueries({
          queryKey: ["user", userId, "project", projectId, "conversations"],
        }),
        queryClient.invalidateQueries({
          queryKey: queryKeys.mainReferenceCandidates(...scope),
        }),
        queryClient.invalidateQueries({
          queryKey: ["user", userId, "project", projectId, "stage", stageId],
        }),
        ...(branchId
          ? [
              queryClient.invalidateQueries({
                queryKey: queryKeys.branchTurns(...scope, branchId),
              }),
            ]
          : []),
        queryClient.invalidateQueries({
          queryKey: ["user", userId, "project", projectId, "knowledge-items"],
        }),
        queryClient.invalidateQueries({
          queryKey: queryKeys.contextBox(userId, projectId),
        }),
      ]);
      if (nextStage) onSelectStage(nextStage);
      if (nextBranch || kind === "delete") onSelectBranch(nextBranch);
      toast({
        title:
          kind === "merge" || kind === "condense"
            ? "Đã lưu vào KB"
            : "Đã cập nhật hội thoại",
        variant: "success",
      });
      onClose();
    },
  });

  const canSubmit =
    !mutation.isPending &&
    validEdit &&
    (!needsTitle || archivedBranch || Boolean(title.trim())) &&
    (!needsSelection || selected.length > 0) &&
    (!jobId || (review && Boolean(draftText.trim())));
  const submit = (event: FormEvent) => {
    event.preventDefault();
    if (canSubmit) mutation.mutate();
  };
  const isDestructive = kind === "delete" || kind === "deleteTurn";
  const jobEnded =
    job.data?.status === "FAILED" || job.data?.status === "CANCELLED";
  const error = mutation.error ?? job.error;

  return (
    <Dialog
      open
      onOpenChange={(open) => {
        if (!open && !mutation.isPending) onClose();
      }}
      className="max-h-[90dvh] overflow-y-auto"
    >
      <DialogHeader>
        <DialogTitle>{titles[kind]}</DialogTitle>
        {isDestructive && (
          <DialogDescription>
            Thao tác này xóa nguồn hội thoại đã chọn.
          </DialogDescription>
        )}
      </DialogHeader>
      <form onSubmit={submit}>
        <DialogBody className="space-y-4">
          {error && (
            <AlertBanner
              variant="destructive"
              title="Không thể thực hiện"
              description={getApiErrorMessage(error)}
            />
          )}
          {!preview && !jobId && (
            <>
              {(needsTitle || kind === "rollover" || kind === "macro-fork") && (
                <label className="block space-y-1 text-sm">
                  <span>
                    Tên {needsTitle ? "nhánh phụ" : "Main Stage (tùy chọn)"}
                  </span>
                  <Input
                    value={title}
                    required={needsTitle && !archivedBranch}
                    disabled={archivedBranch}
                    onChange={(event) => setTitle(event.target.value)}
                  />
                  {archivedBranch && (
                    <span className="text-muted-foreground">
                      Khôi phục nhánh sang trạng thái hoạt động trước khi đổi
                      tên.
                    </span>
                  )}
                </label>
              )}
              {kind === "edit" && (
                <label className="block space-y-1 text-sm">
                  <span>Trạng thái</span>
                  <Select
                    value={status}
                    onChange={(event) =>
                      setStatus(
                        event.target.value as "" | "ACTIVE" | "ARCHIVED",
                      )
                    }
                  >
                    <option value="">Giữ nguyên</option>
                    <option value="ACTIVE">Đang hoạt động</option>
                    {!archivedBranch && (
                      <option value="ARCHIVED">Lưu trữ</option>
                    )}
                  </Select>
                </label>
              )}
              {kind === "retroactive" && (
                <p className="text-sm">
                  Chọn các lượt liên tiếp sau lượt neo #{action.turn.sequenceNo}
                  .
                </p>
              )}
              {kind === "condense" && (
                <label className="block space-y-1 text-sm">
                  <span>Phạm vi cô đọng</span>
                  <Select
                    value={mode}
                    onChange={(event) =>
                      setMode(
                        event.target.value === "ALL" ? "ALL" : "CHERRY_PICK",
                      )
                    }
                  >
                    <option value="ALL">Toàn bộ nhánh</option>
                    <option value="CHERRY_PICK">Các lượt được chọn</option>
                  </Select>
                </label>
              )}
              {needsSelection && (
                <TurnSelection
                  turns={selectable}
                  selected={selected}
                  onChange={setSelected}
                />
              )}
            </>
          )}
          {preview && (
            <AlertBanner
              variant="warning"
              title={preview.title}
              description={`${preview.turnIds.length} lượt sẽ chuyển khỏi Main. Tri thức gốc của các lượt này sẽ không còn được truy xuất tự động.`}
            />
          )}
          {jobId && (
            <div className="space-y-3">
              <p role="status" className="text-sm">
                {jobEnded
                  ? "Tác vụ cô đọng chưa hoàn tất."
                  : review
                    ? "Duyệt bản nháp trước khi lưu."
                    : "Đang cô đọng…"}{" "}
                {job.data?.errorCode}
              </p>
              {job.error && (
                <Button
                  type="button"
                  variant="outline"
                  onClick={() => void job.refetch()}
                >
                  Tải lại trạng thái
                </Button>
              )}
              {jobEnded && (
                <Button
                  type="button"
                  variant="outline"
                  onClick={() => {
                    setJobId(undefined);
                    setDraft(undefined);
                  }}
                >
                  Thử lại
                </Button>
              )}
              {review && (
                <label className="block space-y-1 text-sm">
                  <span>Bản nháp</span>
                  <Textarea
                    rows={6}
                    value={draftText}
                    onChange={(event) => setDraft(event.target.value)}
                  />
                </label>
              )}
            </div>
          )}
        </DialogBody>
        <DialogFooter>
          <Button
            type="button"
            variant="outline"
            disabled={mutation.isPending}
            onClick={() => (preview ? setPreview(undefined) : onClose())}
          >
            {preview ? "Quay lại" : "Đóng"}
          </Button>
          <Button
            type="submit"
            variant={isDestructive ? "destructive" : "default"}
            disabled={!canSubmit}
          >
            {mutation.isPending
              ? "Đang xử lý…"
              : kind === "retroactive" && !preview
                ? "Xem trước"
                : review
                  ? "Lưu vào KB"
                  : titles[kind]}
          </Button>
        </DialogFooter>
      </form>
    </Dialog>
  );
}
