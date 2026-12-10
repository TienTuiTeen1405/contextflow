"use client";

import Link from "next/link";
import { useState, type FormEvent } from "react";
import {
  ArrowRight,
  FolderKanban,
  Pencil,
  Plus,
  SlidersHorizontal,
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
  buttonVariants,
  Card,
  CardContent,
  CardDescription,
  CardFooter,
  CardHeader,
  CardTitle,
  Dialog,
  DialogBody,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Input,
  Select,
  Textarea,
} from "@/components/ui";
import { getApiErrorMessage } from "@/lib/api/client";
import { useIntelligenceTemplates } from "@/lib/api/use-intelligence-templates";
import { ExportButton } from "@/modules/export";
import { ProjectDeletionDialog } from "./project-deletion-dialog";
import { ROUTES } from "@/lib/routes";
import { useCurrentUser } from "@/modules/account";
import type { ProjectView, ProjectWritableStatus } from "../api/project.api";
import {
  useCreateProject,
  usePatchProject,
  useProjects,
} from "../hooks/use-projects";

type StatusFilter = "ALL" | ProjectWritableStatus;

function ProjectFormDialog({
  open,
  onOpenChange,
  userId,
  editingProject,
  isSubmitting,
  onSubmit,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  userId: string;
  editingProject: ProjectView | null;
  isSubmitting: boolean;
  onSubmit: (values: {
    name: string;
    description: string | null;
    status: ProjectWritableStatus;
    ruleTemplateIds: string[];
    skillTemplateIds: string[];
  }) => void;
}) {
  const [name, setName] = useState(editingProject?.name ?? "");
  const [description, setDescription] = useState(
    editingProject?.description ?? "",
  );
  const [status, setStatus] = useState<ProjectWritableStatus>(
    editingProject?.status === "ARCHIVED" ? "ARCHIVED" : "ACTIVE",
  );
  const [selectedRuleIds, setSelectedRuleIds] = useState<string[]>([]);
  const [selectedSkillIds, setSelectedSkillIds] = useState<string[]>([]);

  const { data: templates } = useIntelligenceTemplates(
    open && !editingProject && userId ? userId : undefined,
  );
  const ruleTemplates = (templates ?? []).filter(
    (item) => item.templateType === "PROJECT_RULE",
  );
  const skillTemplates = (templates ?? []).filter(
    (item) => item.templateType === "PROJECT_SKILL",
  );

  const toggleId = (list: string[], id: string): string[] =>
    list.includes(id) ? list.filter((item) => item !== id) : [...list, id];

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    const trimmedName = name.trim();
    if (!trimmedName) return;
    onSubmit({
      name: trimmedName,
      description: description.trim() || null,
      status,
      ruleTemplateIds: selectedRuleIds,
      skillTemplateIds: selectedSkillIds,
    });
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogHeader>
        <DialogTitle>
          {editingProject ? "Chỉnh sửa dự án" : "Tạo dự án mới"}
        </DialogTitle>
        <DialogDescription>
          Mỗi dự án sở hữu hệ thống hội thoại, Knowledge Base và Source of Truth
          cô lập hoàn toàn.
        </DialogDescription>
      </DialogHeader>
      <form onSubmit={handleSubmit}>
        <DialogBody className="space-y-4">
          <label className="block space-y-1.5 text-sm">
            <span className="font-medium">Tên dự án</span>
            <Input
              value={name}
              onChange={(event) => setName(event.target.value)}
              placeholder="Ví dụ: ContextFlow Core V6"
              required
            />
          </label>
          <label className="block space-y-1.5 text-sm">
            <span className="font-medium">Mô tả</span>
            <Textarea
              value={description}
              onChange={(event) => setDescription(event.target.value)}
              placeholder="Mục tiêu hoặc phạm vi dự án (tùy chọn)"
              rows={3}
            />
          </label>
          {editingProject ? (
            <label className="block space-y-1.5 text-sm">
              <span className="font-medium">Trạng thái</span>
              <Select
                value={status}
                onChange={(event) =>
                  setStatus(event.target.value as ProjectWritableStatus)
                }
              >
                <option value="ACTIVE">ACTIVE (Đang hoạt động)</option>
                <option value="ARCHIVED">ARCHIVED (Lưu trữ / Chỉ đọc)</option>
              </Select>
            </label>
          ) : null}
          {!editingProject &&
          (ruleTemplates.length > 0 || skillTemplates.length > 0) ? (
            <div className="space-y-3 rounded-xl border border-border bg-muted/20 p-3">
              <p className="text-xs font-medium text-muted-foreground">
                Áp dụng mẫu từ thư viện (Copy-on-Create — bản sao độc lập với
                mẫu quản trị)
              </p>

              {ruleTemplates.length > 0 ? (
                <div className="space-y-1.5">
                  <div className="flex items-center justify-between text-xs font-medium">
                    <span>Mẫu Project Rule</span>
                    <Badge variant="outline">
                      Đã chọn {selectedRuleIds.length}
                    </Badge>
                  </div>
                  <div className="max-h-32 space-y-1.5 overflow-y-auto pr-1">
                    {ruleTemplates.map((tpl) => {
                      const checked = selectedRuleIds.includes(tpl.id);
                      return (
                        <label
                          key={tpl.id}
                          className="flex cursor-pointer items-center justify-between gap-2 rounded-lg border border-border bg-surface px-2.5 py-1.5 text-xs hover:bg-muted/40"
                        >
                          <span className="flex min-w-0 items-center gap-2">
                            <input
                              type="checkbox"
                              checked={checked}
                              onChange={() =>
                                setSelectedRuleIds((prev) =>
                                  toggleId(prev, tpl.id),
                                )
                              }
                            />
                            <span className="truncate font-medium">
                              {tpl.name}
                            </span>
                          </span>
                          {tpl.defaultEnforcementLevel ? (
                            <Badge
                              variant={
                                tpl.defaultEnforcementLevel === "MANDATORY"
                                  ? "destructive"
                                  : "secondary"
                              }
                            >
                              {tpl.defaultEnforcementLevel}
                            </Badge>
                          ) : null}
                        </label>
                      );
                    })}
                  </div>
                </div>
              ) : null}

              {skillTemplates.length > 0 ? (
                <div className="space-y-1.5">
                  <div className="flex items-center justify-between text-xs font-medium">
                    <span>Mẫu Project Skill</span>
                    <Badge variant="outline">
                      Đã chọn {selectedSkillIds.length}
                    </Badge>
                  </div>
                  <div className="max-h-32 space-y-1.5 overflow-y-auto pr-1">
                    {skillTemplates.map((tpl) => {
                      const checked = selectedSkillIds.includes(tpl.id);
                      return (
                        <label
                          key={tpl.id}
                          className="flex cursor-pointer items-center justify-between gap-2 rounded-lg border border-border bg-surface px-2.5 py-1.5 text-xs hover:bg-muted/40"
                        >
                          <span className="flex min-w-0 items-center gap-2">
                            <input
                              type="checkbox"
                              checked={checked}
                              onChange={() =>
                                setSelectedSkillIds((prev) =>
                                  toggleId(prev, tpl.id),
                                )
                              }
                            />
                            <span className="truncate font-medium">
                              {tpl.name}
                            </span>
                          </span>
                          <Badge variant="success">SKILL</Badge>
                        </label>
                      );
                    })}
                  </div>
                </div>
              ) : null}
            </div>
          ) : null}
        </DialogBody>
        <DialogFooter>
          <Button
            type="button"
            variant="outline"
            onClick={() => onOpenChange(false)}
            disabled={isSubmitting}
          >
            Hủy
          </Button>
          <Button type="submit" disabled={isSubmitting}>
            {isSubmitting
              ? "Đang lưu..."
              : editingProject
                ? "Cập nhật"
                : "Tạo dự án"}
          </Button>
        </DialogFooter>
      </form>
    </Dialog>
  );
}

export function ProjectsScreen() {
  const { toast } = useToast();
  const {
    data: user,
    isLoading: userLoading,
    error: userError,
  } = useCurrentUser();
  const userId = user?.id ?? "";

  const [deletingProjectId, setDeletingProjectId] = useState<string>();
  const [statusFilter, setStatusFilter] = useState<StatusFilter>("ALL");
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingProject, setEditingProject] = useState<ProjectView | null>(
    null,
  );

  const {
    data: projectsPage,
    isLoading: projectsLoading,
    error: projectsError,
  } = useProjects(user?.id, {
    status: statusFilter === "ALL" ? undefined : statusFilter,
    page: 0,
    size: 50,
  });

  const createProject = useCreateProject(userId);
  const patchProject = usePatchProject(userId);

  const handleOpenCreate = () => {
    setEditingProject(null);
    setDialogOpen(true);
  };

  const handleOpenEdit = (project: ProjectView) => {
    setEditingProject(project);
    setDialogOpen(true);
  };

  if (userLoading || projectsLoading) {
    return (
      <div className="mx-auto max-w-5xl space-y-4 px-6 py-10">
        <Skeleton className="h-10 w-64" />
        <div className="grid gap-4 sm:grid-cols-2">
          <Skeleton className="h-44 rounded-2xl" />
          <Skeleton className="h-44 rounded-2xl" />
        </div>
      </div>
    );
  }

  if (userError || projectsError) {
    return (
      <div className="mx-auto max-w-5xl px-6 py-10">
        <AlertBanner
          variant="destructive"
          title="Không thể tải danh sách dự án"
          description={getApiErrorMessage(userError ?? projectsError)}
        />
      </div>
    );
  }

  const projects = projectsPage?.items ?? [];

  return (
    <div className="mx-auto max-w-5xl px-6 py-10">
      <div className="mb-6 flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Dự án của bạn</h1>
          <p className="mt-1 text-sm text-muted-foreground">
            Quản lý các không gian làm việc, hội thoại chính và tri thức dự án.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <Select
            aria-label="Lọc trạng thái dự án"
            value={statusFilter}
            onChange={(event) =>
              setStatusFilter(event.target.value as StatusFilter)
            }
            className="w-44"
          >
            <option value="ALL">Tất cả trạng thái</option>
            <option value="ACTIVE">Đang hoạt động</option>
            <option value="ARCHIVED">Đã lưu trữ</option>
          </Select>

          <Button onClick={handleOpenCreate}>
            <Plus size={16} />
            Tạo dự án
          </Button>
        </div>
      </div>

      {projects.length === 0 ? (
        <EmptyState
          icon={<FolderKanban size={22} />}
          title="Chưa có dự án nào"
          description="Tạo dự án đầu tiên để khởi tạo không gian hội thoại, Project Intelligence và tri thức dùng chung."
          action={
            <Button onClick={handleOpenCreate}>
              <Plus size={16} />
              Tạo dự án mới
            </Button>
          }
        />
      ) : (
        <div className="grid gap-4 sm:grid-cols-2">
          {projects.map((project) => (
            <Card key={project.id} className="flex flex-col justify-between">
              <CardHeader>
                <div className="flex items-start justify-between gap-3">
                  <div className="min-w-0">
                    <CardTitle className="truncate">{project.name}</CardTitle>
                    <CardDescription className="mt-1 line-clamp-2">
                      {project.description || "Không có mô tả."}
                    </CardDescription>
                  </div>
                  <Badge
                    variant={
                      project.status === "ACTIVE"
                        ? "success"
                        : project.status === "DELETING"
                          ? "destructive"
                          : "secondary"
                    }
                  >
                    {project.status}
                  </Badge>
                </div>
              </CardHeader>
              <CardContent className="pt-0">
                <div className="flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
                  <Badge variant="outline">
                    Project Intelligence:{" "}
                    {project.projectIntelligenceEnabled ? "ON" : "OFF"}
                  </Badge>
                  <span>
                    Cập nhật:{" "}
                    {new Date(project.updatedAt).toLocaleDateString("vi-VN")}
                  </span>
                </div>
              </CardContent>
              <CardFooter className="flex-wrap justify-between gap-2">
                {project.status !== "DELETING" && (
                  <div className="flex flex-wrap gap-2">
                    <ExportButton
                      userId={userId}
                      targets={[
                        {
                          exportScope: "PROJECT_ARCHIVE",
                          projectId: project.id,
                        },
                        {
                          exportScope: "PROJECT_CONFIGURATION",
                          projectId: project.id,
                        },
                      ]}
                    />
                    <Button
                      variant="ghost"
                      size="sm"
                      onClick={() => setDeletingProjectId(project.id)}
                    >
                      Xóa project
                    </Button>
                  </div>
                )}
                <div className="flex items-center gap-1">
                  <Button
                    variant="ghost"
                    size="sm"
                    onClick={() => handleOpenEdit(project)}
                  >
                    <Pencil size={14} />
                    Sửa
                  </Button>
                  <Link
                    href={ROUTES.projectIntelligence(project.id)}
                    className={buttonVariants({ variant: "ghost", size: "sm" })}
                  >
                    <SlidersHorizontal size={14} />
                    Intelligence
                  </Link>
                </div>
                <Link
                  href={ROUTES.projectWorkspace(project.id)}
                  className={buttonVariants({ size: "sm" })}
                >
                  Mở workspace
                  <ArrowRight size={14} />
                </Link>
              </CardFooter>
            </Card>
          ))}
        </div>
      )}

      {deletingProjectId && (
        <ProjectDeletionDialog
          key={deletingProjectId}
          userId={userId}
          projectId={deletingProjectId}
          onClose={() => setDeletingProjectId(undefined)}
        />
      )}
      <ProjectFormDialog
        key={`${editingProject?.id ?? "new"}-${String(dialogOpen)}`}
        open={dialogOpen}
        onOpenChange={setDialogOpen}
        userId={userId}
        editingProject={editingProject}
        isSubmitting={createProject.isPending || patchProject.isPending}
        onSubmit={(values) => {
          if (editingProject) {
            patchProject.mutate(
              {
                projectId: editingProject.id,
                input: {
                  name: values.name,
                  description: values.description,
                  status: values.status,
                },
              },
              {
                onSuccess: () => {
                  setDialogOpen(false);
                  toast({ title: "Đã cập nhật dự án", variant: "success" });
                },
                onError: (error) => {
                  toast({
                    title: "Không thể cập nhật dự án",
                    description: getApiErrorMessage(error),
                    variant: "destructive",
                  });
                },
              },
            );
          } else {
            createProject.mutate(
              {
                name: values.name,
                description: values.description,
                ruleTemplateIds: values.ruleTemplateIds,
                skillTemplateIds: values.skillTemplateIds,
              },
              {
                onSuccess: () => {
                  setDialogOpen(false);
                  toast({ title: "Đã tạo dự án mới", variant: "success" });
                },
                onError: (error) => {
                  toast({
                    title: "Không thể tạo dự án",
                    description: getApiErrorMessage(error),
                    variant: "destructive",
                  });
                },
              },
            );
          }
        }}
      />
    </div>
  );
}
