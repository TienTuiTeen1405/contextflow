"use client";

import { useState } from "react";
import { Cpu, Save } from "lucide-react";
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
} from "@/components/ui";
import { getApiErrorMessage } from "@/lib/api/client";
import type { AdminTaskModelView } from "../api/admin.api";
import {
  useAdminTaskModels,
  useUpdateAdminTaskModel,
} from "../hooks/use-admin";

export interface AdminTaskModelsPanelProps {
  currentUserId: string;
}

function TaskModelRow({
  item,
  currentUserId,
}: {
  item: AdminTaskModelView;
  currentUserId: string;
}) {
  const { toast } = useToast();
  const updateMutation = useUpdateAdminTaskModel(currentUserId);
  const [primaryModel, setPrimaryModel] = useState(item.primaryModel);
  const [fallbackModel, setFallbackModel] = useState(item.fallbackModel ?? "");

  const isDirty =
    primaryModel.trim() !== item.primaryModel ||
    (fallbackModel.trim() || null) !== (item.fallbackModel ?? null);

  const handleSave = () => {
    const trimmedPrimary = primaryModel.trim();
    if (!trimmedPrimary) return;
    const trimmedFallback = fallbackModel.trim();

    updateMutation.mutate(
      {
        taskType: item.taskType,
        input: {
          primaryModel: trimmedPrimary,
          fallbackModel: trimmedFallback ? trimmedFallback : null,
        },
      },
      {
        onSuccess: (updated) => {
          toast({
            title: `Đã cập nhật ${updated.taskType}`,
            description: `Primary: ${updated.primaryModel}`,
            variant: "success",
          });
        },
        onError: (err) => {
          toast({
            title: `Không thể cập nhật ${item.taskType}`,
            description: getApiErrorMessage(err),
            variant: "destructive",
          });
        },
      },
    );
  };

  return (
    <div className="flex flex-col gap-4 p-4 lg:flex-row lg:items-end lg:justify-between">
      <div className="min-w-0 space-y-1.5 lg:w-72">
        <div className="font-mono text-sm font-semibold text-foreground">
          {item.taskType}
        </div>
        <div className="flex flex-wrap items-center gap-1.5">
          <Badge
            variant={
              item.credentialOwnerScope === "USER" ? "default" : "secondary"
            }
          >
            Key: {item.credentialOwnerScope}
          </Badge>
          <Badge variant="outline">{item.apiInterface}</Badge>
          <Badge variant={item.enabled ? "success" : "destructive"}>
            {item.enabled ? "ENABLED" : "DISABLED"}
          </Badge>
        </div>
        <div className="text-xs text-muted-foreground">
          Cập nhật: {new Date(item.updatedAt).toLocaleString("vi-VN")}
        </div>
      </div>

      <div className="grid flex-1 gap-3 sm:grid-cols-2">
        <label className="block space-y-1 text-xs">
          <span className="font-medium text-muted-foreground">
            Primary Model
          </span>
          <Input
            value={primaryModel}
            onChange={(event) => setPrimaryModel(event.target.value)}
            className="font-mono text-xs"
          />
        </label>
        <label className="block space-y-1 text-xs">
          <span className="font-medium text-muted-foreground">
            Fallback Model (để trống = không dùng)
          </span>
          <Input
            value={fallbackModel}
            onChange={(event) => setFallbackModel(event.target.value)}
            placeholder="null"
            className="font-mono text-xs"
          />
        </label>
      </div>

      <Button
        size="sm"
        disabled={!isDirty || !primaryModel.trim() || updateMutation.isPending}
        onClick={handleSave}
      >
        <Save size={14} />
        {updateMutation.isPending ? "Đang lưu..." : "Lưu"}
      </Button>
    </div>
  );
}

export function AdminTaskModelsPanel({
  currentUserId,
}: AdminTaskModelsPanelProps) {
  const { data, isLoading, error } = useAdminTaskModels(currentUserId);

  return (
    <Card>
      <CardHeader>
        <CardTitle>Đăng ký Model theo Tác vụ (Task Model Registry)</CardTitle>
        <CardDescription>
          Cấu hình model chính (<span className="font-mono">primaryModel</span>)
          và model dự phòng (<span className="font-mono">fallbackModel</span>)
          cho toàn bộ 10 tác vụ AI của hệ thống (bao gồm cả tác vụ dùng key USER
          và PLATFORM).
        </CardDescription>
      </CardHeader>
      <CardContent>
        {isLoading ? (
          <div className="space-y-3">
            <Skeleton className="h-20 w-full rounded-xl" />
            <Skeleton className="h-20 w-full rounded-xl" />
            <Skeleton className="h-20 w-full rounded-xl" />
          </div>
        ) : error ? (
          <AlertBanner
            variant="destructive"
            title="Không thể tải Task Model Registry"
            description={getApiErrorMessage(error)}
          />
        ) : !data || data.length === 0 ? (
          <EmptyState
            icon={<Cpu size={20} />}
            title="Không có tác vụ nào được đăng ký"
          />
        ) : (
          <div className="divide-y divide-border rounded-xl border border-border bg-surface">
            {data.map((item) => (
              <TaskModelRow
                key={`${item.taskType}-${item.updatedAt}`}
                item={item}
                currentUserId={currentUserId}
              />
            ))}
          </div>
        )}
      </CardContent>
    </Card>
  );
}
