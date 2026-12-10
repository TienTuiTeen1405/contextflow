"use client";

import { useState } from "react";
import { Save, SlidersHorizontal } from "lucide-react";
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
import type {
  AdminPlatformSettingView,
  AdminSettingKey,
} from "../api/admin.api";
import {
  useAdminPlatformSettings,
  useUpdateAdminPlatformSetting,
} from "../hooks/use-admin";

export interface AdminSettingsPanelProps {
  currentUserId: string;
}

const SETTING_LABELS: Record<
  AdminSettingKey,
  { title: string; hint: string; step: string }
> = {
  max_input_tokens_soft_cap: {
    title: "Ngưỡng mềm Input Tokens (Context Compiler)",
    hint: "Số nguyên dương (1 – 2,000,000).",
    step: "1",
  },
  explicit_ref_cap_ratio: {
    title: "Tỉ lệ ngân sách cho trích dẫn & @Main",
    hint: "Số thực trong khoảng (0, 1], ví dụ 0.30.",
    step: "0.05",
  },
  embedding_worker_tpm_limit: {
    title: "Giới hạn TPM của Embedding Outbox Worker",
    hint: "Số nguyên dương tokens/phút (1 – 10,000,000).",
    step: "1000",
  },
};

function SettingRow({
  setting,
  currentUserId,
}: {
  setting: AdminPlatformSettingView;
  currentUserId: string;
}) {
  const { toast } = useToast();
  const updateMutation = useUpdateAdminPlatformSetting(currentUserId);
  const initialValue = String(setting.settingValue ?? "");
  const [valueInput, setValueInput] = useState(initialValue);
  const [descriptionInput, setDescriptionInput] = useState(
    setting.description ?? "",
  );

  const key = setting.settingKey as AdminSettingKey;
  const meta = SETTING_LABELS[key] ?? {
    title: setting.settingKey,
    hint: "",
    step: "any",
  };

  const handleSave = () => {
    const parsed = Number(valueInput);
    if (!Number.isFinite(parsed)) {
      toast({
        title: "Giá trị không hợp lệ",
        description: "Vui lòng nhập một số hợp lệ.",
        variant: "destructive",
      });
      return;
    }

    updateMutation.mutate(
      {
        key,
        input: {
          value: parsed,
          description: descriptionInput.trim() || undefined,
        },
      },
      {
        onSuccess: (updated) => {
          toast({
            title: `Đã lưu ${updated.settingKey}`,
            description: `Giá trị mới: ${String(updated.settingValue)}`,
            variant: "success",
          });
        },
        onError: (err) => {
          toast({
            title: `Không thể lưu ${setting.settingKey}`,
            description: getApiErrorMessage(err),
            variant: "destructive",
          });
        },
      },
    );
  };

  return (
    <Card>
      <CardHeader>
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <CardTitle className="text-base">{meta.title}</CardTitle>
            <CardDescription className="mt-1">
              <span className="font-mono text-xs">{setting.settingKey}</span>
              {meta.hint ? ` — ${meta.hint}` : ""}
            </CardDescription>
          </div>
          <Badge variant={setting.configured ? "success" : "secondary"}>
            {setting.configured ? "Đã tùy chỉnh DB" : "Mặc định hệ thống"}
          </Badge>
        </div>
      </CardHeader>
      <CardContent className="space-y-4">
        <div className="grid gap-4 sm:grid-cols-3">
          <label className="block space-y-1 text-sm">
            <span className="font-medium">Giá trị hiện tại</span>
            <Input
              type="number"
              step={meta.step}
              value={valueInput}
              onChange={(event) => setValueInput(event.target.value)}
              className="font-mono"
            />
            <span className="block text-xs text-muted-foreground">
              Mặc định:{" "}
              <span className="font-mono">{String(setting.defaultValue)}</span>
            </span>
          </label>
          <label className="block space-y-1 text-sm sm:col-span-2">
            <span className="font-medium">Mô tả cấu hình</span>
            <Input
              value={descriptionInput}
              onChange={(event) => setDescriptionInput(event.target.value)}
            />
            {setting.updatedAt ? (
              <span className="block text-xs text-muted-foreground">
                Cập nhật lúc{" "}
                {new Date(setting.updatedAt).toLocaleString("vi-VN")}
              </span>
            ) : null}
          </label>
        </div>

        <div className="flex justify-end">
          <Button
            size="sm"
            onClick={handleSave}
            disabled={updateMutation.isPending}
          >
            <Save size={14} />
            {updateMutation.isPending ? "Đang lưu..." : "Lưu tham số"}
          </Button>
        </div>
      </CardContent>
    </Card>
  );
}

export function AdminSettingsPanel({ currentUserId }: AdminSettingsPanelProps) {
  const { data, isLoading, error } = useAdminPlatformSettings(currentUserId);

  if (isLoading) {
    return (
      <div className="space-y-4">
        <Skeleton className="h-44 w-full rounded-2xl" />
        <Skeleton className="h-44 w-full rounded-2xl" />
      </div>
    );
  }

  if (error) {
    return (
      <AlertBanner
        variant="destructive"
        title="Không thể tải tham số nền tảng"
        description={getApiErrorMessage(error)}
      />
    );
  }

  if (!data || data.length === 0) {
    return (
      <EmptyState
        icon={<SlidersHorizontal size={20} />}
        title="Không có tham số nền tảng nào"
      />
    );
  }

  return (
    <div className="space-y-4">
      {data.map((setting) => (
        <SettingRow
          key={`${setting.settingKey}-${setting.updatedAt ?? "default"}`}
          setting={setting}
          currentUserId={currentUserId}
        />
      ))}
    </div>
  );
}
