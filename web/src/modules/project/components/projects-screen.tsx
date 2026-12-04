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
  editingProject,
  isSubmitting,
  onSubmit,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  editingProject: ProjectView | null;
  isSubmitting: boolean;
  onSubmit: (values: {
    name: string;
    description: string | null;
    status: ProjectWritableStatus;
  }) => void;
}) {
  const [name, setName] = useState(editingProject?.name ?? "");
  const [description, setDescription] = useState(
    editingProject?.description ?? "",
  );
  const [status, setStatus] = useState<ProjectWritableStatus>(
    editingProject?.status === "ARCHIVED" ? "ARCHIVED" : "ACTIVE",
  );

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    const trimmedName = name.trim();
    if (!trimmedName) return;
    onSubmit({
      name: trimmedName,
      description: description.trim() || null,
      status,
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
        </DialogBody>
        <DialogFooter>
          <Button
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
  const { data: user, isLoading: userLoading, error: userError } =
    useCurrentUser();
  const userId = user?.id ?? "";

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
              <CardFooter className="justify-between">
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

      <ProjectFormDialog
        key={`${editingProject?.id ?? "new"}-${String(dialogOpen)}`}
        open={dialogOpen}
        onOpenChange={setDialogOpen}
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
                ruleTemplateIds: [],
                skillTemplateIds: [],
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
