"use client";

import {
  Activity,
  ArrowRight,
  Cpu,
  Gauge,
  KeyRound,
  SlidersHorizontal,
  Users,
} from "lucide-react";
import { AlertBanner, Skeleton } from "@/components/feedback";
import {
  Badge,
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui";
import type { AdminTab } from "@/lib/routes";
import {
  useAdminEmbeddingOutbox,
  useAdminJobs,
  useAdminPlatformCredential,
  useAdminPlatformSettings,
  useAdminQuotaLimits,
  useAdminTaskModels,
  useAdminUsers,
} from "../hooks/use-admin";

export interface AdminOverviewPanelProps {
  currentUserId: string;
  onNavigate: (tab: AdminTab) => void;
}

export function AdminOverviewPanel({
  currentUserId,
  onNavigate,
}: AdminOverviewPanelProps) {
  const usersQuery = useAdminUsers(currentUserId, { page: 0, size: 1 });
  const credQuery = useAdminPlatformCredential(currentUserId);
  const jobsQuery = useAdminJobs(currentUserId, { page: 0, size: 5 });
  const configBlockedQuery = useAdminEmbeddingOutbox(currentUserId, {
    page: 0,
    size: 1,
    status: "CONFIGURATION_BLOCKED",
  });
  const quotaBlockedQuery = useAdminEmbeddingOutbox(currentUserId, {
    page: 0,
    size: 1,
    status: "HARD_QUOTA_BLOCKED",
  });
  const taskModelsQuery = useAdminTaskModels(currentUserId);
  const settingsQuery = useAdminPlatformSettings(currentUserId);
  const quotasQuery = useAdminQuotaLimits(currentUserId);

  const isLoading =
    usersQuery.isLoading ||
    credQuery.isLoading ||
    jobsQuery.isLoading ||
    configBlockedQuery.isLoading ||
    quotaBlockedQuery.isLoading;

  const platformConfigured = Boolean(credQuery.data?.credentialId);
  const configBlockedCount = configBlockedQuery.data?.totalElements ?? 0;
  const quotaBlockedCount = quotaBlockedQuery.data?.totalElements ?? 0;
  const totalBlockedCount = configBlockedCount + quotaBlockedCount;
  const configuredSettingsCount =
    settingsQuery.data?.filter((s) => s.configured).length ?? 0;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight">
            Bảng điều hành Quản trị Hệ thống
          </h1>
          <p className="mt-1 text-sm text-muted-foreground">
            Không gian điều hành riêng cho quản trị viên — theo dõi bảo mật, cấu
            hình AI, tác vụ nền và hạn mức toàn hệ thống.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <Button variant="outline" onClick={() => onNavigate("credentials")}>
            <KeyRound size={15} />
            Kiểm tra Platform Key
          </Button>
          <Button onClick={() => onNavigate("jobs")}>
            <Activity size={15} />
            Giám sát Jobs &amp; Outbox
          </Button>
        </div>
      </div>

      {!isLoading && totalBlockedCount > 0 ? (
        <AlertBanner
          variant="warning"
          title={`Có ${totalBlockedCount} tác vụ Embedding Outbox đang bị chặn`}
          description={`CONFIGURATION_BLOCKED: ${configBlockedCount} • HARD_QUOTA_BLOCKED: ${quotaBlockedCount}. Kiểm tra Platform Key hoặc hạn mức rồi nhấn Resume để chạy lại.`}
          action={
            <Button size="sm" onClick={() => onNavigate("jobs")}>
              Mở Jobs &amp; Outbox
            </Button>
          }
        />
      ) : null}

      {!isLoading && !platformConfigured ? (
        <AlertBanner
          variant="warning"
          title="Chưa cấu hình Platform Credential trong DB"
          description="Các tác vụ nền (Embedding, Condensation, Chapter AI) hiện phụ thuộc biến môi trường fallback nếu có. Thiết lập khóa nền tảng ở mục Khóa & KEK."
          action={
            <Button
              size="sm"
              variant="outline"
              onClick={() => onNavigate("credentials")}
            >
              Thiết lập khóa
            </Button>
          }
        />
      ) : null}

      {isLoading ? (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <Skeleton className="h-28 w-full rounded-2xl" />
          <Skeleton className="h-28 w-full rounded-2xl" />
          <Skeleton className="h-28 w-full rounded-2xl" />
          <Skeleton className="h-28 w-full rounded-2xl" />
        </div>
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <Card>
            <CardContent className="pt-5">
              <div className="flex items-center justify-between text-xs font-semibold text-muted-foreground">
                <span>Tài khoản hệ thống</span>
                <Badge variant="default">ADM-01</Badge>
              </div>
              <div className="mt-2 text-2xl font-bold">
                {usersQuery.data?.totalElements ?? 0}
              </div>
              <div className="mt-1 text-xs text-muted-foreground">
                Tổng tài khoản đã đăng ký
              </div>
            </CardContent>
          </Card>

          <Card>
            <CardContent className="pt-5">
              <div className="flex items-center justify-between text-xs font-semibold text-muted-foreground">
                <span>Platform Credential</span>
                <Badge variant={platformConfigured ? "success" : "warning"}>
                  {platformConfigured ? "ACTIVE" : "CHƯA CÀI"}
                </Badge>
              </div>
              <div className="mt-2 font-mono text-xl font-bold">
                {platformConfigured
                  ? `${credQuery.data?.maskedLabel ?? "****"} (v${credQuery.data?.credentialVersion ?? 1})`
                  : "Chưa có"}
              </div>
              <div className="mt-1 text-xs text-muted-foreground">
                Tier: {credQuery.data?.declaredTier ?? "N/A"}
              </div>
            </CardContent>
          </Card>

          <Card>
            <CardContent className="pt-5">
              <div className="flex items-center justify-between text-xs font-semibold text-muted-foreground">
                <span>Outbox bị chặn</span>
                <Badge
                  variant={totalBlockedCount > 0 ? "destructive" : "success"}
                >
                  {totalBlockedCount > 0 ? "CẦN XỬ LÝ" : "ỔN ĐỊNH"}
                </Badge>
              </div>
              <div className="mt-2 text-2xl font-bold">{totalBlockedCount}</div>
              <div className="mt-1 text-xs text-muted-foreground">
                Config: {configBlockedCount} • Quota: {quotaBlockedCount}
              </div>
            </CardContent>
          </Card>

          <Card>
            <CardContent className="pt-5">
              <div className="flex items-center justify-between text-xs font-semibold text-muted-foreground">
                <span>Tổng AI Jobs</span>
                <Badge variant="secondary">ADM-06</Badge>
              </div>
              <div className="mt-2 text-2xl font-bold">
                {jobsQuery.data?.totalElements ?? 0}
              </div>
              <div className="mt-1 text-xs text-muted-foreground">
                Ghi nhận trong bảng ai_jobs
              </div>
            </CardContent>
          </Card>
        </div>
      )}

      <Card>
        <CardHeader>
          <CardTitle>Lối tắt phân hệ quản trị</CardTitle>
          <CardDescription>
            Truy cập nhanh các cấu hình trọng yếu của nền tảng.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-4">
            <button
              type="button"
              onClick={() => onNavigate("users")}
              className="flex cursor-pointer flex-col justify-between rounded-xl border border-border bg-surface p-4 text-left transition-colors hover:bg-muted/50"
            >
              <div className="flex items-center justify-between">
                <Users size={18} className="text-primary" />
                <ArrowRight size={14} className="text-muted-foreground" />
              </div>
              <div className="mt-3 font-semibold">Tài khoản &amp; Vai trò</div>
              <div className="mt-1 text-xs text-muted-foreground">
                Quản lý quyền ADMIN/USER và khóa tài khoản
              </div>
            </button>

            <button
              type="button"
              onClick={() => onNavigate("models")}
              className="flex cursor-pointer flex-col justify-between rounded-xl border border-border bg-surface p-4 text-left transition-colors hover:bg-muted/50"
            >
              <div className="flex items-center justify-between">
                <Cpu size={18} className="text-primary" />
                <Badge variant="outline">
                  {taskModelsQuery.data?.length ?? 10} tác vụ
                </Badge>
              </div>
              <div className="mt-3 font-semibold">Task Model Registry</div>
              <div className="mt-1 text-xs text-muted-foreground">
                Model chính &amp; fallback cho 10 tác vụ AI
              </div>
            </button>

            <button
              type="button"
              onClick={() => onNavigate("settings")}
              className="flex cursor-pointer flex-col justify-between rounded-xl border border-border bg-surface p-4 text-left transition-colors hover:bg-muted/50"
            >
              <div className="flex items-center justify-between">
                <SlidersHorizontal size={18} className="text-primary" />
                <Badge variant="outline">
                  {configuredSettingsCount}/{settingsQuery.data?.length ?? 3}{" "}
                  tùy chỉnh
                </Badge>
              </div>
              <div className="mt-3 font-semibold">Tham số nền tảng</div>
              <div className="mt-1 text-xs text-muted-foreground">
                Soft cap, explicit ref ratio &amp; TPM limit
              </div>
            </button>

            <button
              type="button"
              onClick={() => onNavigate("quotas")}
              className="flex cursor-pointer flex-col justify-between rounded-xl border border-border bg-surface p-4 text-left transition-colors hover:bg-muted/50"
            >
              <div className="flex items-center justify-between">
                <Gauge size={18} className="text-primary" />
                <Badge variant="outline">
                  {quotasQuery.data?.length ?? 0} quy tắc
                </Badge>
              </div>
              <div className="mt-3 font-semibold">Hạn mức sử dụng</div>
              <div className="mt-1 text-xs text-muted-foreground">
                GLOBAL_DEFAULT, USER và PROJECT
              </div>
            </button>
          </div>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <CardTitle>AI Jobs gần đây</CardTitle>
              <CardDescription>
                5 tác vụ mới nhất trong hàng đợi xử lý nền.
              </CardDescription>
            </div>
            <Button
              size="sm"
              variant="outline"
              onClick={() => onNavigate("jobs")}
            >
              Xem tất cả
            </Button>
          </div>
        </CardHeader>
        <CardContent>
          {jobsQuery.isLoading ? (
            <Skeleton className="h-28 w-full rounded-xl" />
          ) : !jobsQuery.data || jobsQuery.data.items.length === 0 ? (
            <div className="text-sm text-muted-foreground">
              Chưa có AI Job nào được ghi nhận.
            </div>
          ) : (
            <div className="divide-y divide-border rounded-xl border border-border">
              {jobsQuery.data.items.map((job) => (
                <div
                  key={job.id}
                  className="flex flex-wrap items-center justify-between gap-2 px-4 py-3 text-xs"
                >
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-mono font-semibold text-foreground">
                      {job.jobType}
                    </span>
                    <Badge
                      variant={
                        job.status === "COMPLETED"
                          ? "success"
                          : job.status === "FAILED"
                            ? "destructive"
                            : "warning"
                      }
                    >
                      {job.status}
                    </Badge>
                    {job.errorCode ? (
                      <Badge variant="destructive">{job.errorCode}</Badge>
                    ) : null}
                  </div>
                  <div className="font-mono text-muted-foreground">
                    {new Date(job.createdAt).toLocaleString("vi-VN")}
                  </div>
                </div>
              ))}
            </div>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
