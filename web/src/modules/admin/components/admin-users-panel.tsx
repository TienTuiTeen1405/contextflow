"use client";

import { useState } from "react";
import { ChevronLeft, ChevronRight, Search, Users } from "lucide-react";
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
import type { AdminUserView, UserRole, UserStatus } from "../api/admin.api";
import { useAdminUsers, usePatchAdminUser } from "../hooks/use-admin";

export interface AdminUsersPanelProps {
  currentUserId: string;
}

export function AdminUsersPanel({ currentUserId }: AdminUsersPanelProps) {
  const { toast } = useToast();
  const [page, setPage] = useState(0);
  const [emailInput, setEmailInput] = useState("");
  const [emailQuery, setEmailQuery] = useState("");
  const [roleFilter, setRoleFilter] = useState<UserRole | "">("");
  const [statusFilter, setStatusFilter] = useState<UserStatus | "">("");

  const { data, isLoading, error } = useAdminUsers(currentUserId, {
    page,
    size: 15,
    email: emailQuery,
    role: roleFilter,
    status: statusFilter,
  });

  const patchMutation = usePatchAdminUser(currentUserId);

  const handlePatch = (
    target: AdminUserView,
    patch: { role?: UserRole; status?: UserStatus },
  ) => {
    patchMutation.mutate(
      { targetUserId: target.id, input: patch },
      {
        onSuccess: (updated) => {
          toast({
            title: "Đã cập nhật tài khoản",
            description: `${updated.email} (${updated.role} • ${updated.status})`,
            variant: "success",
          });
        },
        onError: (err) => {
          toast({
            title: "Không thể cập nhật tài khoản",
            description: getApiErrorMessage(err),
            variant: "destructive",
          });
        },
      },
    );
  };

  return (
    <div className="space-y-6">
      <Card>
        <CardHeader>
          <CardTitle>Quản lý tài khoản &amp; vai trò (ADM-01)</CardTitle>
          <CardDescription>
            Tìm kiếm tài khoản theo email, lọc vai trò hoặc trạng thái và điều
            chỉnh quyền quản trị. Bạn không thể tự hạ quyền hoặc vô hiệu hóa tài
            khoản đang đăng nhập.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <form
            onSubmit={(event) => {
              event.preventDefault();
              setPage(0);
              setEmailQuery(emailInput.trim());
            }}
            className="grid gap-3 md:grid-cols-4"
          >
            <div className="md:col-span-2 flex gap-2">
              <Input
                value={emailInput}
                onChange={(event) => setEmailInput(event.target.value)}
                placeholder="Tìm theo email..."
                aria-label="Tìm theo email"
              />
              <Button type="submit" variant="outline">
                <Search size={16} />
                Tìm
              </Button>
            </div>
            <Select
              value={roleFilter}
              aria-label="Lọc vai trò"
              onChange={(event) => {
                setPage(0);
                setRoleFilter(event.target.value as UserRole | "");
              }}
            >
              <option value="">Tất cả vai trò</option>
              <option value="ADMIN">ADMIN</option>
              <option value="USER">USER</option>
            </Select>
            <Select
              value={statusFilter}
              aria-label="Lọc trạng thái"
              onChange={(event) => {
                setPage(0);
                setStatusFilter(event.target.value as UserStatus | "");
              }}
            >
              <option value="">Tất cả trạng thái</option>
              <option value="ACTIVE">ACTIVE</option>
              <option value="DISABLED">DISABLED</option>
            </Select>
          </form>

          {isLoading ? (
            <div className="space-y-3">
              <Skeleton className="h-16 w-full rounded-xl" />
              <Skeleton className="h-16 w-full rounded-xl" />
              <Skeleton className="h-16 w-full rounded-xl" />
            </div>
          ) : error ? (
            <AlertBanner
              variant="destructive"
              title="Không thể tải danh sách người dùng"
              description={getApiErrorMessage(error)}
            />
          ) : !data || data.items.length === 0 ? (
            <EmptyState
              icon={<Users size={20} />}
              title="Không có tài khoản nào khớp bộ lọc"
              description="Thử thay đổi từ khóa email hoặc bỏ bộ lọc vai trò/trạng thái."
            />
          ) : (
            <>
              <div className="divide-y divide-border rounded-xl border border-border bg-surface">
                {data.items.map((user) => {
                  const isSelf = user.id === currentUserId;
                  return (
                    <div
                      key={user.id}
                      className="flex flex-col gap-3 p-4 lg:flex-row lg:items-center lg:justify-between"
                    >
                      <div className="min-w-0 space-y-1">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="font-medium text-foreground">
                            {user.displayName}
                          </span>
                          <Badge
                            variant={
                              user.role === "ADMIN" ? "default" : "secondary"
                            }
                          >
                            {user.role}
                          </Badge>
                          <Badge
                            variant={
                              user.status === "ACTIVE"
                                ? "success"
                                : "destructive"
                            }
                          >
                            {user.status}
                          </Badge>
                          {isSelf ? (
                            <Badge variant="outline">Tài khoản hiện tại</Badge>
                          ) : null}
                        </div>
                        <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-muted-foreground">
                          <span className="font-mono">{user.email}</span>
                          <span className="font-mono">{user.id}</span>
                          <span>
                            Đăng nhập:{" "}
                            {user.loginMethods.length > 0
                              ? user.loginMethods.join(", ")
                              : "Chưa thiết lập"}
                          </span>
                        </div>
                      </div>

                      <div className="flex flex-wrap items-center gap-2">
                        <Button
                          size="sm"
                          variant="outline"
                          disabled={isSelf || patchMutation.isPending}
                          onClick={() =>
                            handlePatch(user, {
                              role: user.role === "ADMIN" ? "USER" : "ADMIN",
                            })
                          }
                        >
                          {user.role === "ADMIN"
                            ? "Hạ xuống USER"
                            : "Nâng lên ADMIN"}
                        </Button>
                        <Button
                          size="sm"
                          variant={
                            user.status === "ACTIVE"
                              ? "destructive"
                              : "secondary"
                          }
                          disabled={isSelf || patchMutation.isPending}
                          onClick={() =>
                            handlePatch(user, {
                              status:
                                user.status === "ACTIVE"
                                  ? "DISABLED"
                                  : "ACTIVE",
                            })
                          }
                        >
                          {user.status === "ACTIVE"
                            ? "Vô hiệu hóa"
                            : "Kích hoạt lại"}
                        </Button>
                      </div>
                    </div>
                  );
                })}
              </div>

              <div className="flex items-center justify-between text-xs text-muted-foreground">
                <span>
                  Trang {data.page + 1} / {Math.max(1, data.totalPages)} • Tổng{" "}
                  {data.totalElements} tài khoản
                </span>
                <div className="flex items-center gap-2">
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={page === 0}
                    onClick={() => setPage((prev) => Math.max(0, prev - 1))}
                  >
                    <ChevronLeft size={14} />
                    Trước
                  </Button>
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={!data.hasNext}
                    onClick={() => setPage((prev) => prev + 1)}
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
