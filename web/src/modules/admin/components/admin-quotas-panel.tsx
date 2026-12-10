"use client";

import { useState, type FormEvent } from "react";
import { Gauge, Save, Trash2 } from "lucide-react";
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
import type { QuotaScopeType } from "../api/admin.api";
import {
  useAdminQuotaLimits,
  useDeleteAdminQuotaLimit,
  useUpsertAdminQuotaLimit,
} from "../hooks/use-admin";

export interface AdminQuotasPanelProps {
  currentUserId: string;
}

function parseOptionalNonNegInt(raw: string): number | null {
  const trimmed = raw.trim();
  if (!trimmed) return null;
  const parsed = Number(trimmed);
  if (!Number.isInteger(parsed) || parsed < 0) {
    throw new Error("Giá trị hạn mức phải là số nguyên >= 0.");
  }
  return parsed;
}

export function AdminQuotasPanel({ currentUserId }: AdminQuotasPanelProps) {
  const { toast } = useToast();
  const [scopeFilter, setScopeFilter] = useState<QuotaScopeType | "">("");

  const { data, isLoading, error } = useAdminQuotaLimits(currentUserId, {
    scopeType: scopeFilter,
  });

  const upsertMutation = useUpsertAdminQuotaLimit(currentUserId);
  const deleteMutation = useDeleteAdminQuotaLimit(currentUserId);

  const [scopeType, setScopeType] = useState<QuotaScopeType>("GLOBAL_DEFAULT");
  const [scopeId, setScopeId] = useState("");
  const [maxMonthlyTokens, setMaxMonthlyTokens] = useState("");
  const [maxProjectRules, setMaxProjectRules] = useState("");
  const [maxProjectSkills, setMaxProjectSkills] = useState("");
  const [maxStorageBytes, setMaxStorageBytes] = useState("");

  const handleSave = (event: FormEvent) => {
    event.preventDefault();
    try {
      const tokens = parseOptionalNonNegInt(maxMonthlyTokens);
      const rules = parseOptionalNonNegInt(maxProjectRules);
      const skills = parseOptionalNonNegInt(maxProjectSkills);
      const storage = parseOptionalNonNegInt(maxStorageBytes);

      upsertMutation.mutate(
        {
          scopeType,
          scopeId:
            scopeType === "GLOBAL_DEFAULT" ? null : scopeId.trim() || null,
          maxMonthlyTokens: tokens,
          maxProjectRules: rules,
          maxProjectSkills: skills,
          maxStorageBytes: storage,
        },
        {
          onSuccess: (saved) => {
            toast({
              title: "Đã lưu hạn mức sử dụng",
              description: `${saved.scopeType}${saved.scopeId ? ` (${saved.scopeId})` : ""}`,
              variant: "success",
            });
          },
          onError: (err) => {
            toast({
              title: "Không thể lưu hạn mức",
              description: getApiErrorMessage(err),
              variant: "destructive",
            });
          },
        },
      );
    } catch (err) {
      toast({
        title: "Dữ liệu không hợp lệ",
        description:
          err instanceof Error ? err.message : "Vui lòng kiểm tra lại.",
        variant: "destructive",
      });
    }
  };

  return (
    <div className="space-y-6">
      <Card>
        <CardHeader>
          <CardTitle>Thiết lập / Cập nhật hạn mức (ADM-07)</CardTitle>
          <CardDescription>
            Hỗ trợ 3 tầng ưu tiên:{" "}
            <span className="font-mono">GLOBAL_DEFAULT</span>,{" "}
            <span className="font-mono">USER</span> và{" "}
            <span className="font-mono">PROJECT</span>. Để trống trường nào
            nghĩa là không đặt trần ở cấp đó.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSave} className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <label className="block space-y-1 text-sm">
                <span className="font-medium">Phạm vi (Scope Type)</span>
                <Select
                  value={scopeType}
                  onChange={(event) =>
                    setScopeType(event.target.value as QuotaScopeType)
                  }
                >
                  <option value="GLOBAL_DEFAULT">GLOBAL_DEFAULT</option>
                  <option value="USER">USER</option>
                  <option value="PROJECT">PROJECT</option>
                </Select>
              </label>
              <label className="block space-y-1 text-sm">
                <span className="font-medium">
                  Scope ID (UUID của User hoặc Project)
                </span>
                <Input
                  value={scopeId}
                  onChange={(event) => setScopeId(event.target.value)}
                  disabled={scopeType === "GLOBAL_DEFAULT"}
                  required={scopeType !== "GLOBAL_DEFAULT"}
                  placeholder={
                    scopeType === "GLOBAL_DEFAULT"
                      ? "Không áp dụng cho GLOBAL_DEFAULT"
                      : "00000000-0000-0000-0000-000000000000"
                  }
                  className="font-mono text-xs"
                />
              </label>
            </div>

            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <label className="block space-y-1 text-sm">
                <span className="font-medium">Max Monthly Tokens</span>
                <Input
                  type="number"
                  min={0}
                  value={maxMonthlyTokens}
                  onChange={(event) => setMaxMonthlyTokens(event.target.value)}
                  placeholder="vd: 1000000"
                  className="font-mono"
                />
              </label>
              <label className="block space-y-1 text-sm">
                <span className="font-medium">Max Project Rules</span>
                <Input
                  type="number"
                  min={0}
                  value={maxProjectRules}
                  onChange={(event) => setMaxProjectRules(event.target.value)}
                  placeholder="vd: 20"
                  className="font-mono"
                />
              </label>
              <label className="block space-y-1 text-sm">
                <span className="font-medium">Max Project Skills</span>
                <Input
                  type="number"
                  min={0}
                  value={maxProjectSkills}
                  onChange={(event) => setMaxProjectSkills(event.target.value)}
                  placeholder="vd: 15"
                  className="font-mono"
                />
              </label>
              <label className="block space-y-1 text-sm">
                <span className="font-medium">Max Storage Bytes</span>
                <Input
                  type="number"
                  min={0}
                  value={maxStorageBytes}
                  onChange={(event) => setMaxStorageBytes(event.target.value)}
                  placeholder="vd: 104857600"
                  className="font-mono"
                />
              </label>
            </div>

            <div className="flex justify-end">
              <Button type="submit" disabled={upsertMutation.isPending}>
                <Save size={14} />
                {upsertMutation.isPending ? "Đang lưu..." : "Lưu hạn mức"}
              </Button>
            </div>
          </form>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <CardTitle>Danh sách hạn mức đã cấu hình</CardTitle>
              <CardDescription>
                Lọc theo phạm vi hoặc xóa hạn mức không còn dùng.
              </CardDescription>
            </div>
            <Select
              value={scopeFilter}
              aria-label="Lọc phạm vi hạn mức"
              onChange={(event) =>
                setScopeFilter(event.target.value as QuotaScopeType | "")
              }
              className="w-48"
            >
              <option value="">Tất cả phạm vi</option>
              <option value="GLOBAL_DEFAULT">GLOBAL_DEFAULT</option>
              <option value="USER">USER</option>
              <option value="PROJECT">PROJECT</option>
            </Select>
          </div>
        </CardHeader>
        <CardContent>
          {isLoading ? (
            <div className="space-y-3">
              <Skeleton className="h-20 w-full rounded-xl" />
              <Skeleton className="h-20 w-full rounded-xl" />
            </div>
          ) : error ? (
            <AlertBanner
              variant="destructive"
              title="Không thể tải danh sách hạn mức"
              description={getApiErrorMessage(error)}
            />
          ) : !data || data.length === 0 ? (
            <EmptyState
              icon={<Gauge size={20} />}
              title="Chưa có hạn mức nào được cấu hình"
              description="Tạo hạn mức GLOBAL_DEFAULT, USER hoặc PROJECT bằng biểu mẫu phía trên."
            />
          ) : (
            <div className="divide-y divide-border rounded-xl border border-border bg-surface">
              {data.map((quota) => (
                <div
                  key={quota.id}
                  className="flex flex-col gap-3 p-4 lg:flex-row lg:items-center lg:justify-between"
                >
                  <div className="space-y-1.5">
                    <div className="flex flex-wrap items-center gap-2">
                      <Badge variant="default">{quota.scopeType}</Badge>
                      {quota.scopeId ? (
                        <span className="font-mono text-xs text-foreground">
                          {quota.scopeId}
                        </span>
                      ) : (
                        <span className="text-xs text-muted-foreground">
                          Mặc định toàn hệ thống
                        </span>
                      )}
                    </div>
                    <div className="flex flex-wrap gap-x-4 gap-y-1 font-mono text-xs text-muted-foreground">
                      <span>
                        tokens:{" "}
                        {quota.maxMonthlyTokens?.toLocaleString("en-US") ?? "—"}
                      </span>
                      <span>rules: {quota.maxProjectRules ?? "—"}</span>
                      <span>skills: {quota.maxProjectSkills ?? "—"}</span>
                      <span>
                        storage:{" "}
                        {quota.maxStorageBytes?.toLocaleString("en-US") ?? "—"}
                      </span>
                    </div>
                  </div>

                  <div className="flex items-center gap-2">
                    <Button
                      size="sm"
                      variant="outline"
                      onClick={() => {
                        setScopeType(quota.scopeType);
                        setScopeId(quota.scopeId ?? "");
                        setMaxMonthlyTokens(
                          quota.maxMonthlyTokens != null
                            ? String(quota.maxMonthlyTokens)
                            : "",
                        );
                        setMaxProjectRules(
                          quota.maxProjectRules != null
                            ? String(quota.maxProjectRules)
                            : "",
                        );
                        setMaxProjectSkills(
                          quota.maxProjectSkills != null
                            ? String(quota.maxProjectSkills)
                            : "",
                        );
                        setMaxStorageBytes(
                          quota.maxStorageBytes != null
                            ? String(quota.maxStorageBytes)
                            : "",
                        );
                      }}
                    >
                      Nạp vào form
                    </Button>
                    <Button
                      size="sm"
                      variant="destructive"
                      disabled={deleteMutation.isPending}
                      onClick={() => {
                        deleteMutation.mutate(quota.id, {
                          onSuccess: () => {
                            toast({
                              title: "Đã xóa hạn mức",
                              variant: "success",
                            });
                          },
                          onError: (err) => {
                            toast({
                              title: "Không thể xóa hạn mức",
                              description: getApiErrorMessage(err),
                              variant: "destructive",
                            });
                          },
                        });
                      }}
                    >
                      <Trash2 size={14} />
                      Xóa
                    </Button>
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
