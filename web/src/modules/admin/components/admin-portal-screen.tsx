"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import {
  Activity,
  BookOpen,
  Code2,
  Cpu,
  Gauge,
  KeyRound,
  LayoutDashboard,
  ShieldAlert,
  SlidersHorizontal,
  Users,
} from "lucide-react";
import { AlertBanner, EmptyState, Skeleton } from "@/components/feedback";
import {
  AdminShell,
  type AdminNavGroup,
} from "@/components/layouts/admin-shell";
import { Button } from "@/components/ui";
import { getApiErrorMessage } from "@/lib/api/client";
import { ROUTES, type AdminTab } from "@/lib/routes";
import { useCurrentUser } from "@/modules/account";
import { useWorkspaceUi } from "@/store/workspace-ui.store";
import {
  useAdminEmbeddingOutbox,
  useAdminPlatformCredential,
} from "../hooks/use-admin";
import { AdminCredentialsPanel } from "./admin-credentials-panel";
import { AdminJobsPanel } from "./admin-jobs-panel";
import { AdminOverviewPanel } from "./admin-overview-panel";
import { AdminQuotasPanel } from "./admin-quotas-panel";
import { AdminRoadmapPanel } from "./admin-roadmap-panel";
import { AdminSettingsPanel } from "./admin-settings-panel";
import { AdminTaskModelsPanel } from "./admin-task-models-panel";
import { AdminUsersPanel } from "./admin-users-panel";

export interface AdminPortalScreenProps {
  initialTab: AdminTab;
}

const VALID_TABS: ReadonlySet<AdminTab> = new Set([
  "overview",
  "users",
  "credentials",
  "models",
  "settings",
  "templates",
  "prompts",
  "jobs",
  "quotas",
]);

const TAB_TITLES: Record<AdminTab, string> = {
  overview: "Tổng quan hệ thống",
  users: "Tài khoản & Vai trò (ADM-01)",
  credentials: "Khóa nền tảng & KEK (ADM-02)",
  models: "Task Model Registry (ADM-02)",
  settings: "Tham số nền tảng (ADM-03)",
  templates: "Thư viện mẫu (ADM-04)",
  prompts: "Mẫu Prompt AI (ADM-05)",
  jobs: "Giám sát Jobs & Outbox (ADM-06)",
  quotas: "Hạn mức sử dụng (ADM-07)",
};

export function AdminPortalScreen({ initialTab }: AdminPortalScreenProps) {
  const [tab, setTab] = useState<AdminTab>(initialTab);
  const mainRef = useRef<HTMLElement | null>(null);
  const sidebarCollapsed = useWorkspaceUi((state) => state.sidebarCollapsed);
  const toggleSidebar = useWorkspaceUi((state) => state.toggleSidebar);
  const authMode = useWorkspaceUi((state) => state.authMode);

  const {
    data: currentUser,
    isLoading: userLoading,
    error: userError,
  } = useCurrentUser();

  const adminUserId =
    currentUser?.role === "ADMIN" ? currentUser.id : undefined;

  const platformCredQuery = useAdminPlatformCredential(adminUserId);
  const configBlockedQuery = useAdminEmbeddingOutbox(adminUserId, {
    page: 0,
    size: 1,
    status: "CONFIGURATION_BLOCKED",
  });
  const quotaBlockedQuery = useAdminEmbeddingOutbox(adminUserId, {
    page: 0,
    size: 1,
    status: "HARD_QUOTA_BLOCKED",
  });

  useEffect(() => {
    const syncFromUrl = () => {
      const param = new URLSearchParams(window.location.search).get("tab");
      if (param && VALID_TABS.has(param as AdminTab)) {
        setTab(param as AdminTab);
      } else {
        setTab("overview");
      }
    };
    window.addEventListener("popstate", syncFromUrl);
    return () => window.removeEventListener("popstate", syncFromUrl);
  }, []);

  const handleTabChange = (nextTab: AdminTab) => {
    setTab(nextTab);
    window.history.replaceState(null, "", ROUTES.admin(nextTab));
    mainRef.current?.scrollTo({ top: 0 });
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

  const blockedCount =
    (configBlockedQuery.data?.totalElements ?? 0) +
    (quotaBlockedQuery.data?.totalElements ?? 0);

  const platformKeyBadge = platformCredQuery.data?.credentialId
    ? `Key: ${platformCredQuery.data.maskedLabel ?? "ACTIVE"}`
    : "Key: Chưa cài";

  const navGroups: AdminNavGroup[] = [
    {
      title: "Tổng quan",
      items: [
        {
          id: "overview",
          label: "Tổng quan hệ thống",
          icon: <LayoutDashboard size={16} />,
          active: tab === "overview",
          onSelect: () => handleTabChange("overview"),
        },
      ],
    },
    {
      title: "Nhận dạng & Bảo mật",
      items: [
        {
          id: "users",
          label: "Tài khoản & Vai trò",
          icon: <Users size={16} />,
          active: tab === "users",
          tag: "ADM-01",
          onSelect: () => handleTabChange("users"),
        },
        {
          id: "credentials",
          label: "Khóa nền tảng & KEK",
          icon: <KeyRound size={16} />,
          active: tab === "credentials",
          tag: "ADM-02",
          onSelect: () => handleTabChange("credentials"),
        },
      ],
    },
    {
      title: "Cấu hình AI & Ngữ cảnh",
      items: [
        {
          id: "models",
          label: "Task Model Registry",
          icon: <Cpu size={16} />,
          active: tab === "models",
          tag: "ADM-02",
          onSelect: () => handleTabChange("models"),
        },
        {
          id: "settings",
          label: "Tham số nền tảng",
          icon: <SlidersHorizontal size={16} />,
          active: tab === "settings",
          tag: "ADM-03",
          onSelect: () => handleTabChange("settings"),
        },
        {
          id: "templates",
          label: "Thư viện mẫu",
          icon: <BookOpen size={16} />,
          active: tab === "templates",
          tag: "Nhánh 2",
          tagVariant: "muted",
          onSelect: () => handleTabChange("templates"),
        },
        {
          id: "prompts",
          label: "Mẫu Prompt AI",
          icon: <Code2 size={16} />,
          active: tab === "prompts",
          tag: "Nhánh 3",
          tagVariant: "muted",
          onSelect: () => handleTabChange("prompts"),
        },
      ],
    },
    {
      title: "Vận hành & Hạn mức",
      items: [
        {
          id: "jobs",
          label: "Jobs & Outbox",
          icon: <Activity size={16} />,
          active: tab === "jobs",
          tag: blockedCount > 0 ? `${blockedCount} chặn` : "ADM-06",
          tagVariant: blockedCount > 0 ? "warning" : "default",
          onSelect: () => handleTabChange("jobs"),
        },
        {
          id: "quotas",
          label: "Hạn mức sử dụng",
          icon: <Gauge size={16} />,
          active: tab === "quotas",
          tag: "ADM-07",
          onSelect: () => handleTabChange("quotas"),
        },
      ],
    },
  ];

  return (
    <AdminShell
      groups={navGroups}
      activeTitle={TAB_TITLES[tab]}
      sidebarCollapsed={sidebarCollapsed}
      onToggleSidebar={toggleSidebar}
      authMode={authMode}
      adminDisplayName={currentUser.displayName}
      adminEmail={currentUser.email}
      platformKeyBadge={platformKeyBadge}
      mainRef={mainRef}
    >
      {tab === "overview" ? (
        <AdminOverviewPanel
          currentUserId={currentUser.id}
          onNavigate={handleTabChange}
        />
      ) : null}

      {tab === "users" ? (
        <AdminUsersPanel currentUserId={currentUser.id} />
      ) : null}

      {tab === "credentials" ? (
        <AdminCredentialsPanel currentUserId={currentUser.id} />
      ) : null}

      {tab === "models" ? (
        <AdminTaskModelsPanel currentUserId={currentUser.id} />
      ) : null}

      {tab === "settings" ? (
        <AdminSettingsPanel currentUserId={currentUser.id} />
      ) : null}

      {tab === "templates" ? (
        <AdminRoadmapPanel
          featureCode="ADM-04"
          title="Thư viện mẫu Intelligence Templates (ADM-04)"
          branchName="feature/m4-admin-intelligence-templates"
          description="Phân hệ này sẽ được triển khai ở Nhánh 2 sau khi hoàn tất phần vận hành hiện tại."
          highlights={[
            "CRUD mẫu Persona, Project Rule (kèm defaultEnforcementLevel) và Project Skill.",
            "Mở khóa copy-on-create từ sourceTemplateId (PersonalSkill) và ruleTemplateIds/skillTemplateIds (Project).",
            "Bản sao của user/project độc lập với thay đổi hoặc xóa mẫu quản trị về sau.",
          ]}
        />
      ) : null}

      {tab === "prompts" ? (
        <AdminRoadmapPanel
          featureCode="ADM-05"
          title="Quản lý Mẫu Prompt AI (ADM-05)"
          branchName="feature/m4-admin-prompt-templates"
          description="Phân hệ này sẽ được triển khai ở Nhánh 3 cùng phần đồng bộ Core Backend và AI Service."
          highlights={[
            "Quản lý phiên bản prompt (version) cho các task_type sinh văn bản.",
            "Kích hoạt an toàn 1 phiên bản ACTIVE duy nhất cho mỗi task_type.",
            "Nối Core Backend đọc bản prompt ACTIVE khi điều phối yêu cầu sang AI Service.",
          ]}
        />
      ) : null}

      {tab === "jobs" ? (
        <AdminJobsPanel currentUserId={currentUser.id} />
      ) : null}

      {tab === "quotas" ? (
        <AdminQuotasPanel currentUserId={currentUser.id} />
      ) : null}
    </AdminShell>
  );
}
