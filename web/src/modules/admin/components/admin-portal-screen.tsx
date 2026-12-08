"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { ShieldAlert } from "lucide-react";
import { AlertBanner, EmptyState, Skeleton } from "@/components/feedback";
import {
  Button,
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
} from "@/components/ui";
import { getApiErrorMessage } from "@/lib/api/client";
import { ROUTES, type AdminTab } from "@/lib/routes";
import { useCurrentUser } from "@/modules/account";
import { AdminCredentialsPanel } from "./admin-credentials-panel";
import { AdminJobsPanel } from "./admin-jobs-panel";
import { AdminQuotasPanel } from "./admin-quotas-panel";
import { AdminSettingsPanel } from "./admin-settings-panel";
import { AdminTaskModelsPanel } from "./admin-task-models-panel";
import { AdminUsersPanel } from "./admin-users-panel";

export interface AdminPortalScreenProps {
  initialTab: AdminTab;
}

export function AdminPortalScreen({ initialTab }: AdminPortalScreenProps) {
  const router = useRouter();
  const [tab, setTab] = useState<AdminTab>(initialTab);
  const {
    data: currentUser,
    isLoading: userLoading,
    error: userError,
  } = useCurrentUser();

  const handleTabChange = (next: string) => {
    const validTab = next as AdminTab;
    setTab(validTab);
    router.replace(ROUTES.admin(validTab));
  };

  if (userLoading) {
    return (
      <div className="mx-auto max-w-6xl space-y-4 px-6 py-8">
        <Skeleton className="h-10 w-64 rounded-xl" />
        <Skeleton className="h-12 w-full rounded-xl" />
        <Skeleton className="h-64 w-full rounded-2xl" />
      </div>
    );
  }

  if (userError) {
    return (
      <div className="mx-auto max-w-4xl px-6 py-8">
        <AlertBanner
          variant="destructive"
          title="Không thể xác định quyền truy cập quản trị"
          description={getApiErrorMessage(userError)}
        />
      </div>
    );
  }

  if (!currentUser || currentUser.role !== "ADMIN") {
    return (
      <div className="mx-auto max-w-3xl px-6 py-12">
        <EmptyState
          icon={<ShieldAlert size={22} />}
          title="Không có quyền truy cập cổng quản trị (403)"
          description="Khu vực này chỉ dành cho tài khoản có vai trò ADMIN. Nếu đang demo trên local, hãy khởi chạy Core Backend bằng lệnh npm run dev:core:admin."
          action={
            <Link href={ROUTES.projects}>
              <Button variant="outline">Quay lại danh sách dự án</Button>
            </Link>
          }
        />
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-6xl px-6 py-8">
      <div className="mb-6">
        <h1 className="text-2xl font-semibold">Cổng quản trị hệ thống</h1>
        <p className="mt-1 text-sm text-muted-foreground">
          Quản lý tài khoản, khóa nền tảng &amp; KEK, mô hình tác vụ AI, tham số
          ngữ cảnh, tác vụ nền và hạn mức sử dụng.
        </p>
      </div>

      <Tabs value={tab} onValueChange={handleTabChange}>
        <TabsList className="flex-wrap">
          <TabsTrigger value="users">Tài khoản (ADM-01)</TabsTrigger>
          <TabsTrigger value="credentials">Khóa &amp; KEK (ADM-02)</TabsTrigger>
          <TabsTrigger value="models">Task Models (ADM-02)</TabsTrigger>
          <TabsTrigger value="settings">Tham số nền tảng (ADM-03)</TabsTrigger>
          <TabsTrigger value="jobs">Jobs &amp; Outbox (ADM-06)</TabsTrigger>
          <TabsTrigger value="quotas">Hạn mức (ADM-07)</TabsTrigger>
        </TabsList>

        <TabsContent value="users">
          <AdminUsersPanel currentUserId={currentUser.id} />
        </TabsContent>

        <TabsContent value="credentials">
          <AdminCredentialsPanel currentUserId={currentUser.id} />
        </TabsContent>

        <TabsContent value="models">
          <AdminTaskModelsPanel currentUserId={currentUser.id} />
        </TabsContent>

        <TabsContent value="settings">
          <AdminSettingsPanel currentUserId={currentUser.id} />
        </TabsContent>

        <TabsContent value="jobs">
          <AdminJobsPanel currentUserId={currentUser.id} />
        </TabsContent>

        <TabsContent value="quotas">
          <AdminQuotasPanel currentUserId={currentUser.id} />
        </TabsContent>
      </Tabs>
    </div>
  );
}
