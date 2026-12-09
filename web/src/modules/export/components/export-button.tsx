"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Download } from "lucide-react";
import { useState, type FormEvent } from "react";
import { AlertBanner } from "@/components/feedback";
import {
  Button,
  Dialog,
  DialogBody,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Select,
} from "@/components/ui";
import { getApiErrorMessage, hasApiErrorCode } from "@/lib/api/client";
import { clearProjectQueries, queryKeys } from "@/lib/api/query-keys";
import { useIdempotencyKey } from "@/lib/api/use-idempotency-key";
import {
  createExport,
  downloadExport,
  type ExportFormat,
  type ExportJob,
  type ExportTarget,
} from "../api/export.api";
import { useExportJob } from "../hooks/use-export-job";

const scopeLabels = {
  PERSONAL_INTELLIGENCE: "Personal Intelligence",
  PROJECT_ARCHIVE: "Toàn bộ project",
  PROJECT_CONFIGURATION: "Cấu hình project",
  CONVERSATION: "Hội thoại đang chọn",
};

const statusLabels: Record<ExportJob["status"], string> = {
  PENDING: "Đang chờ xử lý",
  PROCESSING: "Đang tạo tệp",
  COMPLETED: "Tệp đã sẵn sàng",
  FAILED: "Xuất dữ liệu thất bại",
  EXPIRED: "Tệp đã hết hạn",
  PURGED: "Tệp đã bị dọn",
};

export function ExportButton({
  userId,
  targets,
  compact = false,
}: {
  userId: string;
  targets: [ExportTarget, ...ExportTarget[]];
  compact?: boolean;
}) {
  const [open, setOpen] = useState(false);
  const [scope, setScope] = useState(targets[0].exportScope);
  const [format, setFormat] = useState<ExportFormat>("MARKDOWN");
  const [jobId, setJobId] = useState<string>();
  const target =
    targets.find((entry) => entry.exportScope === scope) ?? targets[0];
  const projectId = "projectId" in target ? target.projectId : undefined;
  const queryClient = useQueryClient();
  const idempotency = useIdempotencyKey();
  const job = useExportJob(userId, projectId, jobId, open);
  const onError = (error: unknown) => {
    if (projectId && hasApiErrorCode(error, "PROJECT_DELETING")) {
      clearProjectQueries(queryClient, userId, projectId);
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "projects"],
      });
    }
  };
  const create = useMutation({
    mutationFn: () =>
      createExport(
        target,
        format,
        idempotency.forRequest("export", [target, format]),
      ),
    onSuccess: (created) => {
      queryClient.setQueryData(
        queryKeys.exportJob(userId, projectId, created.id),
        created,
      );
      setJobId(created.id);
      idempotency.clear();
    },
    onError,
  });
  const download = useMutation({ mutationFn: downloadExport, onError });
  const busy = create.isPending || download.isPending;
  const error = create.error ?? job.error ?? download.error;
  const status = job.data?.status;
  const jobRunning = status === "PENDING" || status === "PROCESSING";
  const resetExport = () => {
    create.reset();
    download.reset();
    setJobId(undefined);
  };
  const handleDismiss = () => {
    if (busy) return;
    if (!jobRunning) resetExport();
    setOpen(false);
  };
  const submit = (event: FormEvent) => {
    event.preventDefault();
    if (!jobId && !busy) create.mutate();
  };

  return (
    <>
      <Button
        type="button"
        size={compact ? "icon" : "sm"}
        variant="outline"
        aria-label="Xuất dữ liệu"
        title="Xuất dữ liệu"
        disabled={!userId}
        onClick={() => setOpen(true)}
      >
        <Download size={15} aria-hidden="true" />
        {!compact && "Xuất dữ liệu"}
      </Button>
      <Dialog
        open={open}
        onOpenChange={(next) => {
          if (!next) handleDismiss();
        }}
      >
        <DialogHeader>
          <DialogTitle>Xuất dữ liệu</DialogTitle>
        </DialogHeader>
        <form onSubmit={submit}>
          <DialogBody className="space-y-4">
            {Boolean(error) && (
              <AlertBanner
                variant="destructive"
                title="Không thể xuất dữ liệu"
                description={getApiErrorMessage(error)}
              />
            )}
            {!jobId ? (
              <>
                <label className="block space-y-1 text-sm">
                  <span>Phạm vi</span>
                  <Select
                    value={target.exportScope}
                    onChange={(event) =>
                      setScope(
                        event.target.value as ExportTarget["exportScope"],
                      )
                    }
                  >
                    {targets.map((entry) => (
                      <option key={entry.exportScope} value={entry.exportScope}>
                        {scopeLabels[entry.exportScope]}
                      </option>
                    ))}
                  </Select>
                </label>
                <label className="block space-y-1 text-sm">
                  <span>Định dạng</span>
                  <Select
                    value={format}
                    onChange={(event) =>
                      setFormat(
                        event.target.value === "JSON" ? "JSON" : "MARKDOWN",
                      )
                    }
                  >
                    <option value="MARKDOWN">Markdown</option>
                    <option value="JSON">JSON</option>
                  </Select>
                </label>
              </>
            ) : (
              <div className="space-y-3 text-sm">
                <p role="status">
                  {status ? statusLabels[status] : "Đang tải trạng thái…"}
                </p>
                {status === "COMPLETED" && (
                  <p className="wrap-anywhere text-muted-foreground">
                    {job.data?.fileName}
                  </p>
                )}
                {job.error && (
                  <Button
                    type="button"
                    size="sm"
                    variant="outline"
                    onClick={() => void job.refetch()}
                  >
                    Tải lại trạng thái
                  </Button>
                )}
              </div>
            )}
          </DialogBody>
          <DialogFooter className="flex-wrap">
            <Button
              type="button"
              variant="outline"
              disabled={busy}
              onClick={handleDismiss}
            >
              Đóng
            </Button>
            {!jobId && (
              <Button type="submit" disabled={busy}>
                {create.isPending ? "Đang gửi…" : "Tạo tệp"}
              </Button>
            )}
            {jobId && (job.error || (status && !jobRunning)) && (
              <Button
                type="button"
                variant="outline"
                disabled={busy}
                onClick={resetExport}
              >
                Xuất tệp khác
              </Button>
            )}
            {job.data?.status === "COMPLETED" && (
              <Button
                type="button"
                disabled={busy}
                onClick={() => {
                  if (job.data) download.mutate(job.data);
                }}
              >
                {download.isPending ? "Đang tải…" : "Tải tệp"}
              </Button>
            )}
          </DialogFooter>
        </form>
      </Dialog>
    </>
  );
}
