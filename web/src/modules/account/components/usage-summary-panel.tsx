"use client";

import { useState } from "react";
import { Activity, BarChart3, Cpu, FolderKanban, Gauge } from "lucide-react";
import { AlertBanner, EmptyState, Skeleton } from "@/components/feedback";
import {
  Badge,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
  Input,
} from "@/components/ui";
import { getApiErrorMessage } from "@/lib/api/client";
import { useCurrentUser } from "../hooks/use-current-user";
import { useUsageSummary } from "../hooks/use-usage-summary";

function getCurrentUtcPeriodYm(): string {
  return new Date().toISOString().slice(0, 7);
}

function getUsageStatusVariant(
  status: string,
): "success" | "warning" | "destructive" | "secondary" {
  if (status === "AVAILABLE") return "success";
  if (status === "PARTIAL") return "warning";
  if (status === "UNAVAILABLE") return "destructive";
  return "secondary";
}

function formatNumber(value: number | null | undefined): string {
  if (value === null || value === undefined) return "—";
  return value.toLocaleString("vi-VN");
}

export function UsageSummaryPanel() {
  const [periodYm, setPeriodYm] = useState<string>(getCurrentUtcPeriodYm);
  const { data: user, isLoading: userLoading } = useCurrentUser();
  const {
    data: summary,
    isLoading: summaryLoading,
    error,
  } = useUsageSummary(user?.id, periodYm);

  if (userLoading || summaryLoading) {
    return (
      <div className="space-y-4">
        <Skeleton className="h-24 w-full rounded-2xl" />
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-4">
          <Skeleton className="h-28 rounded-2xl" />
          <Skeleton className="h-28 rounded-2xl" />
          <Skeleton className="h-28 rounded-2xl" />
          <Skeleton className="h-28 rounded-2xl" />
        </div>
        <Skeleton className="h-64 w-full rounded-2xl" />
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <Card>
        <CardHeader className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <CardTitle>Thống kê Usage &amp; Hạn mức tháng</CardTitle>
            <CardDescription>
              Theo dõi token thực tế từ provider và ước lượng preflight theo kỳ
              UTC YYYY-MM.
            </CardDescription>
          </div>
          <label className="flex items-center gap-2 text-sm">
            <span className="font-medium text-muted-foreground">Kỳ (UTC):</span>
            <Input
              type="month"
              value={periodYm}
              onChange={(event) => {
                if (event.target.value) setPeriodYm(event.target.value);
              }}
              className="w-44"
            />
          </label>
        </CardHeader>
      </Card>

      {error ? (
        <AlertBanner
          variant="destructive"
          title="Không thể tải thống kê Usage"
          description={getApiErrorMessage(error)}
        />
      ) : summary ? (
        <>
          <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-4">
            <Card>
              <CardHeader className="pb-2">
                <CardDescription className="flex items-center gap-1.5">
                  <BarChart3 size={14} />
                  Tổng Tokens ({summary.periodYm})
                </CardDescription>
                <CardTitle className="font-mono text-2xl">
                  {formatNumber(summary.totalTokens)}
                </CardTitle>
              </CardHeader>
              <CardContent className="text-xs text-muted-foreground">
                Input {formatNumber(summary.totalInputTokens)} · Output{" "}
                {formatNumber(summary.totalOutputTokens)}
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="pb-2">
                <CardDescription className="flex items-center gap-1.5">
                  <Activity size={14} />
                  Tổng lượt gọi Provider
                </CardDescription>
                <CardTitle className="font-mono text-2xl">
                  {formatNumber(summary.totalRequests)}
                </CardTitle>
              </CardHeader>
              <CardContent className="text-xs text-muted-foreground">
                Bao gồm chat và các tác vụ nền trong kỳ
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="pb-2">
                <CardDescription className="flex items-center gap-1.5">
                  <Gauge size={14} />
                  Hạn mức tháng (ADM-07)
                </CardDescription>
                <CardTitle className="font-mono text-2xl">
                  {summary.quota.maxMonthlyTokens !== null
                    ? formatNumber(summary.quota.maxMonthlyTokens)
                    : "Không giới hạn"}
                </CardTitle>
              </CardHeader>
              <CardContent className="text-xs text-muted-foreground">
                {summary.quota.quotaRemainingTokens !== null
                  ? `Còn lại: ${formatNumber(summary.quota.quotaRemainingTokens)} tokens`
                  : "Chưa áp dụng trần token cứng"}
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="pb-2">
                <CardDescription className="flex items-center gap-1.5">
                  <Cpu size={14} />
                  Phân bổ theo loại tác vụ
                </CardDescription>
                <CardTitle className="font-mono text-2xl">
                  {summary.byTaskType.length} nhóm
                </CardTitle>
              </CardHeader>
              <CardContent className="text-xs text-muted-foreground">
                Trên {summary.byProject.length} dự án có phát sinh usage
              </CardContent>
            </Card>
          </div>

          <div className="grid gap-6 lg:grid-cols-2">
            <Card>
              <CardHeader>
                <CardTitle className="flex items-center gap-2 text-base">
                  <FolderKanban size={16} />
                  Theo Dự án
                </CardTitle>
              </CardHeader>
              <CardContent>
                {summary.byProject.length === 0 ? (
                  <EmptyState
                    title="Chưa có dữ liệu theo dự án"
                    description="Chưa có lượt gọi provider nào trong kỳ này."
                  />
                ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-xs">
                      <thead>
                        <tr className="border-b border-border text-muted-foreground">
                          <th className="py-2 pr-3 font-medium">Dự án</th>
                          <th className="px-2 py-2 text-right font-medium">
                            Requests
                          </th>
                          <th className="px-2 py-2 text-right font-medium">
                            Input
                          </th>
                          <th className="px-2 py-2 text-right font-medium">
                            Output
                          </th>
                          <th className="py-2 pl-2 text-right font-medium">
                            Tổng
                          </th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-border">
                        {summary.byProject.map((item, idx) => (
                          <tr key={item.projectId ?? `no-proj-${idx}`}>
                            <td className="py-2 pr-3 font-medium">
                              {item.projectName}
                            </td>
                            <td className="px-2 py-2 text-right font-mono">
                              {formatNumber(item.requests)}
                            </td>
                            <td className="px-2 py-2 text-right font-mono">
                              {formatNumber(item.inputTokens)}
                            </td>
                            <td className="px-2 py-2 text-right font-mono">
                              {formatNumber(item.outputTokens)}
                            </td>
                            <td className="py-2 pl-2 text-right font-mono font-semibold">
                              {formatNumber(item.totalTokens)}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </CardContent>
            </Card>

            <Card>
              <CardHeader>
                <CardTitle className="flex items-center gap-2 text-base">
                  <Cpu size={16} />
                  Theo Loại tác vụ
                </CardTitle>
              </CardHeader>
              <CardContent>
                {summary.byTaskType.length === 0 ? (
                  <EmptyState
                    title="Chưa có dữ liệu theo tác vụ"
                    description="Chưa có lượt gọi provider nào trong kỳ này."
                  />
                ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-xs">
                      <thead>
                        <tr className="border-b border-border text-muted-foreground">
                          <th className="py-2 pr-3 font-medium">Task Type</th>
                          <th className="px-2 py-2 text-right font-medium">
                            Requests
                          </th>
                          <th className="px-2 py-2 text-right font-medium">
                            Input
                          </th>
                          <th className="px-2 py-2 text-right font-medium">
                            Output
                          </th>
                          <th className="py-2 pl-2 text-right font-medium">
                            Tổng
                          </th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-border">
                        {summary.byTaskType.map((item) => (
                          <tr key={item.taskType}>
                            <td className="py-2 pr-3 font-mono font-medium">
                              {item.taskType}
                            </td>
                            <td className="px-2 py-2 text-right font-mono">
                              {formatNumber(item.requests)}
                            </td>
                            <td className="px-2 py-2 text-right font-mono">
                              {formatNumber(item.inputTokens)}
                            </td>
                            <td className="px-2 py-2 text-right font-mono">
                              {formatNumber(item.outputTokens)}
                            </td>
                            <td className="py-2 pl-2 text-right font-mono font-semibold">
                              {formatNumber(item.totalTokens)}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </CardContent>
            </Card>
          </div>

          <Card>
            <CardHeader>
              <CardTitle className="text-base">
                Lịch sử gọi Provider gần đây ({summary.recentRecords.length})
              </CardTitle>
              <CardDescription>
                Tách biệt trạng thái đo đếm thực tế từ provider (
                <code>usageStatus</code>) và ước lượng preflight (
                <code>estimatedInputTokens</code>).
              </CardDescription>
            </CardHeader>
            <CardContent>
              {summary.recentRecords.length === 0 ? (
                <EmptyState
                  title="Chưa có bản ghi chi tiết"
                  description="Các lượt gọi AI gần đây sẽ xuất hiện tại đây."
                />
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-xs">
                    <thead>
                      <tr className="border-b border-border text-muted-foreground">
                        <th className="py-2 pr-3 font-medium">Thời điểm</th>
                        <th className="px-2 py-2 font-medium">Tác vụ / Model</th>
                        <th className="px-2 py-2 font-medium">Tier / Trạng thái</th>
                        <th className="px-2 py-2 font-medium">Usage Status</th>
                        <th className="px-2 py-2 text-right font-medium">
                          Input / Output / Tổng thực tế
                        </th>
                        <th className="py-2 pl-2 text-right font-medium">
                          Estimated Input (Preflight)
                        </th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-border">
                      {summary.recentRecords.map((rec) => (
                        <tr key={rec.providerCallId}>
                          <td className="whitespace-nowrap py-2.5 pr-3 text-muted-foreground">
                            {new Date(rec.occurredAt).toLocaleString("vi-VN")}
                          </td>
                          <td className="px-2 py-2.5">
                            <div className="font-mono font-medium">
                              {rec.taskType}
                            </div>
                            <div className="text-[11px] text-muted-foreground">
                              {rec.model}
                            </div>
                          </td>
                          <td className="px-2 py-2.5">
                            <div className="flex flex-wrap gap-1">
                              <Badge variant="outline" className="text-[10px]">
                                {rec.credentialTier}
                              </Badge>
                              <Badge variant="secondary" className="text-[10px]">
                                {rec.executionStatus}
                              </Badge>
                            </div>
                          </td>
                          <td className="px-2 py-2.5">
                            <Badge variant={getUsageStatusVariant(rec.usageStatus)}>
                              {rec.usageStatus}
                            </Badge>
                          </td>
                          <td className="whitespace-nowrap px-2 py-2.5 text-right font-mono">
                            {formatNumber(rec.inputTokens)} /{" "}
                            {formatNumber(rec.outputTokens)} /{" "}
                            <span className="font-semibold">
                              {formatNumber(rec.totalTokens)}
                            </span>
                          </td>
                          <td className="whitespace-nowrap py-2.5 pl-2 text-right font-mono text-muted-foreground">
                            {formatNumber(rec.estimatedInputTokens)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </CardContent>
          </Card>
        </>
      ) : null}
    </div>
  );
}
