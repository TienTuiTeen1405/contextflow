"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState, type FormEvent } from "react";
import { AlertBanner, useToast } from "@/components/feedback";
import {
  Button,
  Dialog,
  DialogBody,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Input,
  Select,
  Textarea,
} from "@/components/ui";
import { getApiErrorMessage, hasApiErrorCode } from "@/lib/api/client";
import { queryKeys } from "@/lib/api/query-keys";
import { useIdempotencyKey } from "@/lib/api/use-idempotency-key";
import { useMainReferenceCandidates } from "@/modules/knowledge";
import {
  chapterApi,
  type Chapter,
  type ChapterCreateInput,
  type ChapterEditInput,
} from "../api/chapter.api";
import { useWorkspaceJob } from "../hooks/use-chapters";

type EditMode = "range" | "split" | "merge";
type JobTarget = { id: string; chapterId?: string };

export function ChaptersDialog({
  userId,
  projectId,
  conversationId,
  stageId,
  onClose,
}: {
  userId: string;
  projectId: string;
  conversationId: string;
  stageId: string;
  onClose: () => void;
}) {
  const api = chapterApi(projectId, conversationId, stageId);
  const queryClient = useQueryClient();
  const candidates = useMainReferenceCandidates(
    userId,
    projectId,
    conversationId,
  );
  const chapters: Chapter[] = (
    candidates.data?.stages.find(({ id }) => id === stageId)?.chapters ?? []
  ).map((item) => ({
    ...item,
    startSequenceNo: item.startSequenceNo ?? null,
    endSequenceNo: item.endSequenceNo ?? null,
    sourceRevision: Number(item.sourceRevision),
  }));
  const { toast } = useToast();
  const idempotency = useIdempotencyKey();
  const [chapter, setChapter] = useState<Chapter>();
  const [mode, setMode] = useState<EditMode>("range");
  const [title, setTitle] = useState("");
  const [start, setStart] = useState("");
  const [end, setEnd] = useState("");
  const [mergeId, setMergeId] = useState("");
  const [job, setJob] = useState<JobTarget>();
  const [editedDraft, setEditedDraft] = useState<string>();
  const [applied, setApplied] = useState<number[]>([]);
  const activeJob = useWorkspaceJob(
    userId,
    projectId,
    conversationId,
    stageId,
    job?.id,
  );
  const jobRunning = Boolean(
    job &&
      !activeJob.error &&
      (!activeJob.data ||
        ["PENDING", "PROCESSING"].includes(activeJob.data.status)),
  );
  const draft = editedDraft ?? activeJob.data?.draft ?? "";
  const outlineKey = queryKeys.outline(userId, projectId, conversationId);
  const mutation = useMutation({
    mutationFn: (action: () => Promise<unknown>) => action(),
    onError: (error) => {
      if (hasApiErrorCode(error, "CONFLICT_STALE_REVISION")) {
        void queryClient.invalidateQueries({
          queryKey: queryKeys.mainReferenceCandidates(
            userId,
            projectId,
            conversationId,
          ),
        });
      }
    },
  });
  const updateOutline = async (message: string) => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: outlineKey }),
      queryClient.invalidateQueries({
        queryKey: queryKeys.contextBox(userId, projectId),
      }),
      queryClient.invalidateQueries({
        queryKey: queryKeys.mainReferenceCandidates(
          userId,
          projectId,
          conversationId,
        ),
      }),
    ]);
    toast({ title: message, variant: "success" });
  };
  const resetEditor = (next?: Chapter) => {
    setChapter(next);
    setMode("range");
    setTitle(next?.title ?? "");
    setStart(next?.startSequenceNo?.toString() ?? "");
    setEnd(next?.endSequenceNo?.toString() ?? "");
    setMergeId("");
    mutation.reset();
  };
  const save = (event: FormEvent) => {
    event.preventDefault();
    mutation.mutate(async () => {
      if (!chapter) {
        await api.create({
          title: title.trim(),
          startSequenceNo: Number(start),
          endSequenceNo: Number(end),
        });
      } else {
        const changes: ChapterEditInput =
          mode === "merge"
            ? { mergeWithChapterId: mergeId }
            : mode === "split"
              ? { splitAtSequenceNo: Number(start), splitTitle: title.trim() }
              : {
                  title: title.trim(),
                  ...(start ? { startSequenceNo: Number(start) } : {}),
                  ...(end ? { endSequenceNo: Number(end) } : {}),
                };
        await api.edit(chapter.id, {
          ...changes,
          expectedRevision: chapter.sourceRevision,
        });
      }
      await updateOutline("Đã cập nhật chương");
      resetEditor();
    });
  };
  const startJob = (chapterId?: string) =>
    mutation.mutate(async () => {
      const key = idempotency.forRequest("chapter-job", chapterId);
      const accepted = chapterId
        ? await api.generate(chapterId, key)
        : await api.detect(key);
      setJob({ id: accepted.jobId, chapterId });
      setEditedDraft(undefined);
      setApplied([]);
      idempotency.clear();
    });
  const applySuggestion = (suggestion: ChapterCreateInput, index: number) =>
    mutation.mutate(async () => {
      await api.create(suggestion);
      setApplied((previous) => [...previous, index]);
      await updateOutline("Đã tạo chương từ đề xuất");
    });
  const approve = () => {
    const summaryId = activeJob.data?.summaryId;
    if (!job?.chapterId || !summaryId) return;
    const chapterId = job.chapterId;
    mutation.mutate(async () => {
      await api.approve(
        chapterId,
        summaryId,
        editedDraft === undefined ? {} : { text: draft.trim() },
      );
      setJob(undefined);
      await updateOutline("Đã duyệt tóm tắt");
    });
  };
  const stale = hasApiErrorCode(mutation.error, "CONFLICT_STALE_REVISION");
  const pending = mutation.isPending;
  const error = mutation.error ?? activeJob.error;

  return (
    <Dialog
      open
      onOpenChange={(open) => {
        if (!open && !pending) onClose();
      }}
      className="max-h-[90dvh] max-w-2xl overflow-y-auto"
    >
      <DialogHeader>
        <DialogTitle>Quản lý chương</DialogTitle>
      </DialogHeader>
      <DialogBody className="space-y-5">
        {error && (
          <AlertBanner
            variant="destructive"
            title={stale ? "Chương đã thay đổi" : "Không thể thực hiện"}
            description={
              stale
                ? "Chọn lại chương từ danh sách để chỉnh sửa phiên bản mới."
                : getApiErrorMessage(error)
            }
          />
        )}
        <div className="space-y-2">
          {candidates.isLoading && (
            <p role="status" className="text-sm">
              Đang tải danh sách chương…
            </p>
          )}
          {candidates.error && (
            <AlertBanner
              variant="destructive"
              title="Không thể tải danh sách chương"
              description={getApiErrorMessage(candidates.error)}
            />
          )}
          {!candidates.isLoading &&
            !candidates.error &&
            chapters.length === 0 && (
              <p className="text-sm text-muted-foreground">
                Main Stage này chưa có chương.
              </p>
            )}
          {chapters.map((item) => (
            <div
              key={item.id}
              className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-border px-3 py-2"
            >
              <p className="min-w-0 wrap-anywhere text-sm font-medium">
                {item.title} · #{item.startSequenceNo ?? "—"}–
                {item.endSequenceNo ?? "—"}
              </p>
              <div className="flex flex-wrap gap-2">
                <Button
                  size="sm"
                  variant="outline"
                  disabled={
                    pending ||
                    candidates.isFetching ||
                    !Number.isSafeInteger(item.sourceRevision) ||
                    item.sourceRevision < 1
                  }
                  onClick={() => resetEditor(item)}
                >
                  Chỉnh sửa
                </Button>
                <Button
                  size="sm"
                  variant="ghost"
                  disabled={pending || jobRunning}
                  onClick={() => startJob(item.id)}
                >
                  Tạo tóm tắt
                </Button>
              </div>
            </div>
          ))}
          <Button
            variant="outline"
            disabled={pending || jobRunning}
            onClick={() => startJob()}
          >
            Đề xuất chương bằng AI
          </Button>
        </div>
        {job && (
          <section className="space-y-3 rounded-lg border border-border p-3">
            <p role="status" className="text-sm font-medium">
              {activeJob.error
                ? "Không tải được trạng thái."
                : jobRunning
                  ? "Đang xử lý…"
                  : (activeJob.data?.errorCode ??
                    (activeJob.data?.status === "COMPLETED"
                      ? "Kết quả AI"
                      : "Tác vụ chưa hoàn tất"))}
            </p>
            {activeJob.error && (
              <Button
                variant="outline"
                onClick={() => void activeJob.refetch()}
              >
                Tải lại trạng thái
              </Button>
            )}
            {activeJob.data?.suggestions?.map((suggestion, index) => (
              <div
                key={index}
                className="flex flex-wrap items-center justify-between gap-2 text-sm"
              >
                <span>
                  {suggestion.title} · #{suggestion.startSequenceNo}–
                  {suggestion.endSequenceNo}
                </span>
                <Button
                  size="sm"
                  variant="outline"
                  disabled={pending || applied.includes(index)}
                  onClick={() => applySuggestion(suggestion, index)}
                >
                  {applied.includes(index) ? "Đã áp dụng" : "Áp dụng"}
                </Button>
              </div>
            ))}
            {activeJob.data?.summaryId && (
              <div className="space-y-2">
                <label className="block space-y-1 text-sm">
                  <span>Bản nháp tóm tắt</span>
                  <Textarea
                    rows={5}
                    value={draft}
                    onChange={(event) => setEditedDraft(event.target.value)}
                  />
                </label>
                <Button disabled={pending || !draft.trim()} onClick={approve}>
                  Duyệt tóm tắt
                </Button>
              </div>
            )}
          </section>
        )}
        <form onSubmit={save} className="space-y-3 border-t border-border pt-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h3 className="text-sm font-semibold">
              {chapter ? `Chỉnh sửa ${chapter.title}` : "Tạo chương thủ công"}
            </h3>
            {chapter && (
              <Button
                type="button"
                variant="ghost"
                size="sm"
                disabled={pending}
                onClick={() => resetEditor()}
              >
                Tạo chương mới
              </Button>
            )}
          </div>
          {chapter && (
            <label className="block space-y-1 text-sm">
              <span>Thao tác</span>
              <Select
                value={mode}
                onChange={(event) => {
                  const next = event.target.value as EditMode;
                  setMode(next);
                  setTitle(next === "split" ? "" : chapter.title);
                  setStart(
                    next === "split"
                      ? ""
                      : (chapter.startSequenceNo?.toString() ?? ""),
                  );
                }}
              >
                <option value="range">Đổi tên hoặc phạm vi</option>
                <option value="split">Chia chương</option>
                <option value="merge">Gộp chương</option>
              </Select>
            </label>
          )}
          {mode === "merge" ? (
            <label className="block space-y-1 text-sm">
              <span>Chương liền kề</span>
              <Select
                required
                value={mergeId}
                onChange={(event) => setMergeId(event.target.value)}
              >
                <option value="">Chọn chương</option>
                {chapters
                  .filter(
                    (item) =>
                      chapter &&
                      Math.abs(item.displayOrder - chapter.displayOrder) === 1,
                  )
                  .map((item) => (
                    <option key={item.id} value={item.id}>
                      {item.title}
                    </option>
                  ))}
              </Select>
            </label>
          ) : (
            <>
              <label className="block space-y-1 text-sm">
                <span>
                  {mode === "split" ? "Tên chương sau điểm chia" : "Tên chương"}
                </span>
                <Input
                  required
                  value={title}
                  onChange={(event) => setTitle(event.target.value)}
                />
              </label>
              <div className="grid gap-3 sm:grid-cols-2">
                <label className="space-y-1 text-sm">
                  <span>
                    {mode === "split" ? "Chia tại lượt số" : "Lượt bắt đầu"}
                  </span>
                  <Input
                    type="number"
                    min={1}
                    required={mode === "split" || !chapter}
                    value={start}
                    onChange={(event) => setStart(event.target.value)}
                  />
                </label>
                {mode === "range" && (
                  <label className="space-y-1 text-sm">
                    <span>Lượt kết thúc</span>
                    <Input
                      type="number"
                      min={start || 1}
                      required={!chapter}
                      value={end}
                      onChange={(event) => setEnd(event.target.value)}
                    />
                  </label>
                )}
              </div>
            </>
          )}
          <Button
            type="submit"
            disabled={pending || stale || (mode !== "merge" && !title.trim())}
          >
            {pending ? "Đang xử lý…" : chapter ? "Lưu thay đổi" : "Tạo chương"}
          </Button>
        </form>
      </DialogBody>
      <DialogFooter>
        <Button variant="outline" disabled={pending} onClick={onClose}>
          Đóng
        </Button>
      </DialogFooter>
    </Dialog>
  );
}
