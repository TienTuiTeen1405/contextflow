"use client";

import { useState } from "react";
import {
  Activity,
  ChevronLeft,
  ChevronRight,
  Play,
  RefreshCw,
} from "lucide-react";
import {
  AlertBanner,
  EmptyState,
  Skeleton,
  useToast,
} from "@/components/feedback";
import {
  Badge,
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
  Input,
  Select,
} from "@/components/ui";
import { getApiErrorMessage } from "@/lib/api/client";
import {
  useAdminEmbeddingOutbox,
  useAdminJobs,
  useResumeEmbeddingOutbox,
} from "../hooks/use-admin";

export interface AdminJobsPanelProps {
  currentUserId: string;
}

const JOB_STATUSES = [
  "PENDING",
  "PROCESSING",
  "REVIEW_REQUIRED",
  "COMPLETED",
  "FAILED",
  "CANCELLED",
] as const;

const JOB_TYPES = [
  "MAIN_STAGE_CONDENSATION",
  "CONVERSATION_CONDENSATION",
  "SUB_BRANCH_CHERRY_PICK_CONDENSE",
  "SUB_BRANCH_CONDENSE_ALL",
  "CHAPTER_TOPIC_DETECTION",
  "CHAPTER_SUMMARY_GENERATION",
  "INDEX_GENERATION_REBUILD",
  "PROJECT_DELETION_CLEANUP",
  "CREDENTIAL_KEK_ROTATION",
] as const;

const OUTBOX_STATUSES = [
  "PENDING",
  "IN_PROGRESS",
  "COMPLETED",
  "CONFIGURATION_BLOCKED",
  "HARD_QUOTA_BLOCKED",
  "FAILED",
  "CANCELLED",
] as const;

function statusVariant(
  status: string,
): "success" | "warning" | "destructive" | "secondary" {
  switch (status) {
    case "COMPLETED":
      return "success";
    case "FAILED":
    case "CONFIGURATION_BLOCKED":
    case "HARD_QUOTA_BLOCKED":
      return "destructive";
    case "PENDING":
    case "PROCESSING":
    case "IN_PROGRESS":
    case "REVIEW_REQUIRED":
      return "warning";
    default:
      return "secondary";
  }
}

export function AdminJobsPanel({ currentUserId }: AdminJobsPanelProps) {
  const { toast } = useToast();

  // AI Jobs state
  const [jobPage, setJobPage] = useState(0);
  const [jobStatus, setJobStatus] = useState("");
  const [jobType, setJobType] = useState("");
  const [jobProjectInput, setJobProjectInput] = useState("");
  const [jobProjectId, setJobProjectId] = useState("");

  // Embedding Outbox state
  const [outboxPage, setOutboxPage] = useState(0);
  const [outboxStatus, setOutboxStatus] = useState("");
  const [outboxProjectInput, setOutboxProjectInput] = useState("");
  const [outboxProjectId, setOutboxProjectId] = useState("");

  const jobsQuery = useAdminJobs(currentUserId, {
    page: jobPage,
    size: 10,
    status: jobStatus,
    jobType,
    projectId: jobProjectId,
  });

  const outboxQuery = useAdminEmbeddingOutbox(currentUserId, {
    page: outboxPage,
    size: 10,
    status: outboxStatus,
    projectId: outboxProjectId,
  });

  const resumeMutation = useResumeEmbeddingOutbox(currentUserId);

  const handleResume = () => {
    const trimmedProjectId = outboxProjectId.trim();
    resumeMutation.mutate(
      trimmedProjectId ? { projectId: trimmedProjectId } : {},
      {
        onSuccess: (res) => {
          toast({
            title: `Đã mở khóa ${res.resumedCount} tác vụ embedding`,
            description: trimmedProjectId
              ? `Áp dụng cho Project ${trimmedProjectId}`
              : "Áp dụng toàn hệ thống (CONFIGURATION_BLOCKED / HARD_QUOTA_BLOCKED)",
            variant: "success",
          });
        },
        onError: (err) => {
          toast({
            title: "Không thể mở khóa Embedding Outbox",
            description: getApiErrorMessage(err),
            variant: "destructive",
          });
        },
      },
    );
  };

  return (
    <div className="space-y-6">
      {/* AI Jobs Section */}
      <Card>
        <CardHeader>
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <CardTitle>Theo dõi AI Jobs (ADM-06)</CardTitle>
              <CardDescription>
                Tra cứu trạng thái các tác vụ nền (
                <span className="font-mono">ai_jobs</span>) bao gồm
                Condensation, Chapter AI, Deletion Cleanup và KEK Rotation.
              </CardDescription>
            </div>
            <Button
              size="sm"
              variant="outline"
              onClick={() => void jobsQuery.refetch()}
              disabled={jobsQuery.isFetching}
            >
              <RefreshCw
                size={14}
                className={jobsQuery.isFetching ? "animate-spin" : undefined}
              />
              Làm mới
            </Button>
          </div>
        </CardHeader>
        <CardContent className="space-y-4">
          <form
            onSubmit={(event) => {
              event.preventDefault();
              setJobPage(0);
              setJobProjectId(jobProjectInput.trim());
            }}
            className="grid gap-3 md:grid-cols-4"
          >
            <Select
              value={jobStatus}
              aria-label="Lọc trạng thái AI Job"
              onChange={(event) => {
                setJobPage(0);
                setJobStatus(event.target.value);
              }}
            >
              <option value="">Tất cả trạng thái</option>
              {JOB_STATUSES.map((s) => (
                <option key={s} value={s}>
                  {s}
                </option>
              ))}
            </Select>
            <Select
              value={jobType}
              aria-label="Lọc loại AI Job"
              onChange={(event) => {
                setJobPage(0);
                setJobType(event.target.value);
              }}
            >
              <option value="">Tất cả jobType</option>
              {JOB_TYPES.map((t) => (
                <option key={t} value={t}>
                  {t}
                </option>
              ))}
            </Select>
            <div className="md:col-span-2 flex gap-2">
              <Input
                value={jobProjectInput}
                onChange={(event) => setJobProjectInput(event.target.value)}
                placeholder="Lọc theo Project UUID (tùy chọn)"
                className="font-mono text-xs"
              />
              <Button type="submit" variant="outline">
                Lọc
              </Button>
            </div>
          </form>

          {jobsQuery.isLoading ? (
            <div className="space-y-2">
              <Skeleton className="h-16 w-full rounded-xl" />
              <Skeleton className="h-16 w-full rounded-xl" />
            </div>
          ) : jobsQuery.error ? (
            <AlertBanner
              variant="destructive"
              title="Không thể tải danh sách AI Jobs"
              description={getApiErrorMessage(jobsQuery.error)}
            />
          ) : !jobsQuery.data || jobsQuery.data.items.length === 0 ? (
            <EmptyState
              icon={<Activity size={20} />}
              title="Chưa có AI Job nào phù hợp"
            />
          ) : (
            <>
              <div className="divide-y divide-border rounded-xl border border-border bg-surface">
                {jobsQuery.data.items.map((job) => (
                  <div key={job.id} className="space-y-2 p-4">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="font-mono text-xs font-semibold">
                          {job.jobType}
                        </span>
                        <Badge variant={statusVariant(job.status)}>
                          {job.status}
                        </Badge>
                        {job.errorCode ? (
                          <Badge variant="destructive">{job.errorCode}</Badge>
                        ) : null}
                      </div>
                      <span className="text-xs text-muted-foreground">
                        Lần thử: {job.attemptNumber} •{" "}
                        {new Date(job.createdAt).toLocaleString("vi-VN")}
                      </span>
                    </div>
                    <div className="flex flex-wrap gap-x-4 gap-y-1 font-mono text-[11px] text-muted-foreground">
                      <span>jobId: {job.id}</span>
                      {job.projectId ? (
                        <span>projectId: {job.projectId}</span>
                      ) : null}
                      {job.targetScopeType ? (
                        <span>
                          scope: {job.targetScopeType}
                          {job.targetScopeId ? `/${job.targetScopeId}` : ""}
                        </span>
                      ) : null}
                    </div>
                    {job.resultPayload ? (
                      <pre className="overflow-x-auto rounded-lg bg-muted/60 p-2 font-mono text-[11px] text-foreground">
                        {JSON.stringify(job.resultPayload)}
                      </pre>
                    ) : null}
                  </div>
                ))}
              </div>

              <div className="flex items-center justify-between text-xs text-muted-foreground">
                <span>
                  Trang {jobsQuery.data.page + 1} /{" "}
                  {Math.max(1, jobsQuery.data.totalPages)} • Tổng{" "}
                  {jobsQuery.data.totalElements} job
                </span>
                <div className="flex items-center gap-2">
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={jobPage === 0}
                    onClick={() => setJobPage((prev) => Math.max(0, prev - 1))}
                  >
                    <ChevronLeft size={14} />
                    Trước
                  </Button>
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={!jobsQuery.data.hasNext}
                    onClick={() => setJobPage((prev) => prev + 1)}
                  >
                    Sau
                    <ChevronRight size={14} />
                  </Button>
                </div>
              </div>
            </>
          )}
        </CardContent>
      </Card>

      {/* Embedding Outbox Section */}
      <Card>
        <CardHeader>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <CardTitle>Hàng đợi Embedding Outbox (CF-DEC-042)</CardTitle>
              <CardDescription>
                Theo dõi các chunk đang chờ hoặc bị chặn và mở khóa các bản ghi{" "}
                <span className="font-mono">CONFIGURATION_BLOCKED</span> /{" "}
                <span className="font-mono">HARD_QUOTA_BLOCKED</span> sau khi đã
                khắc phục khóa hoặc quota.
              </CardDescription>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <Button
                size="sm"
                variant="outline"
                onClick={() => void outboxQuery.refetch()}
                disabled={outboxQuery.isFetching}
              >
                <RefreshCw
                  size={14}
                  className={
                    outboxQuery.isFetching ? "animate-spin" : undefined
                  }
                />
                Làm mới
              </Button>
              <Button
                size="sm"
                onClick={handleResume}
                disabled={resumeMutation.isPending}
              >
                <Play size={14} />
                {resumeMutation.isPending
                  ? "Đang mở khóa..."
                  : outboxProjectId
                    ? "Resume Project đang lọc"
                    : "Resume tất cả bản ghi bị chặn"}
              </Button>
            </div>
          </div>
        </CardHeader>
        <CardContent className="space-y-4">
          <form
            onSubmit={(event) => {
              event.preventDefault();
              setOutboxPage(0);
              setOutboxProjectId(outboxProjectInput.trim());
            }}
            className="grid gap-3 md:grid-cols-3"
          >
            <Select
              value={outboxStatus}
              aria-label="Lọc trạng thái Outbox"
              onChange={(event) => {
                setOutboxPage(0);
                setOutboxStatus(event.target.value);
              }}
            >
              <option value="">Tất cả trạng thái</option>
              {OUTBOX_STATUSES.map((s) => (
                <option key={s} value={s}>
                  {s}
                </option>
              ))}
            </Select>
            <div className="md:col-span-2 flex gap-2">
              <Input
                value={outboxProjectInput}
                onChange={(event) => setOutboxProjectInput(event.target.value)}
                placeholder="Lọc theo Project UUID (tùy chọn)"
                className="font-mono text-xs"
              />
              <Button type="submit" variant="outline">
                Lọc
              </Button>
            </div>
          </form>

          {outboxQuery.isLoading ? (
            <div className="space-y-2">
              <Skeleton className="h-16 w-full rounded-xl" />
              <Skeleton className="h-16 w-full rounded-xl" />
            </div>
          ) : outboxQuery.error ? (
            <AlertBanner
              variant="destructive"
              title="Không thể tải Embedding Outbox"
              description={getApiErrorMessage(outboxQuery.error)}
            />
          ) : !outboxQuery.data || outboxQuery.data.items.length === 0 ? (
            <EmptyState
              icon={<Activity size={20} />}
              title="Không có bản ghi outbox nào phù hợp"
            />
          ) : (
            <>
              <div className="divide-y divide-border rounded-xl border border-border bg-surface">
                {outboxQuery.data.items.map((item) => (
                  <div key={item.id} className="space-y-1.5 p-4">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex flex-wrap items-center gap-2">
                        <Badge variant={statusVariant(item.status)}>
                          {item.status}
                        </Badge>
                        {item.errorCategory ? (
                          <Badge variant="outline">{item.errorCategory}</Badge>
                        ) : null}
                        {item.lastErrorCode ? (
                          <Badge variant="destructive">
                            {item.lastErrorCode}
                          </Badge>
                        ) : null}
                      </div>
                      <span className="text-xs text-muted-foreground">
                        Tokens: {item.estimatedTokens} • Lần thử:{" "}
                        {item.attemptCount}
                      </span>
                    </div>
                    <div className="flex flex-wrap gap-x-4 gap-y-1 font-mono text-[11px] text-muted-foreground">
                      <span>id: {item.id}</span>
                      <span>projectId: {item.projectId}</span>
                      <span>chunkId: {item.chunkId}</span>
                    </div>
                  </div>
                ))}
              </div>

              <div className="flex items-center justify-between text-xs text-muted-foreground">
                <span>
                  Trang {outboxQuery.data.page + 1} /{" "}
                  {Math.max(1, outboxQuery.data.totalPages)} • Tổng{" "}
                  {outboxQuery.data.totalElements} mục
                </span>
                <div className="flex items-center gap-2">
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={outboxPage === 0}
                    onClick={() =>
                      setOutboxPage((prev) => Math.max(0, prev - 1))
                    }
                  >
                    <ChevronLeft size={14} />
                    Trước
                  </Button>
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={!outboxQuery.data.hasNext}
                    onClick={() => setOutboxPage((prev) => prev + 1)}
                  >
                    Sau
                    <ChevronRight size={14} />
                  </Button>
                </div>
              </div>
            </>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
