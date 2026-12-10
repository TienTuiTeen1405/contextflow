"use client";

import { useMemo, useState, type FormEvent } from "react";
import { BookOpen, Pencil, Plus, Search, Trash2 } from "lucide-react";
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
import type {
  IntelligenceTemplateType,
  IntelligenceTemplateView,
  RuleEnforcementLevel,
} from "../api/admin.api";
import {
  useAdminTemplates,
  useCreateAdminTemplate,
  useDeleteAdminTemplate,
  usePatchAdminTemplate,
} from "../hooks/use-admin";

export interface AdminTemplatesPanelProps {
  currentUserId: string;
}

const TEMPLATE_TYPE_LABELS: Record<IntelligenceTemplateType, string> = {
  PERSONA: "Persona",
  PROJECT_RULE: "Project Rule",
  PROJECT_SKILL: "Project Skill",
};

const TEMPLATE_TYPE_VARIANTS: Record<
  IntelligenceTemplateType,
  "default" | "warning" | "success"
> = {
  PERSONA: "default",
  PROJECT_RULE: "warning",
  PROJECT_SKILL: "success",
};

function TemplateFormDialog({
  open,
  onOpenChange,
  editingTemplate,
  isSubmitting,
  onSubmit,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  editingTemplate: IntelligenceTemplateView | null;
  isSubmitting: boolean;
  onSubmit: (values: {
    templateType: IntelligenceTemplateType;
    name: string;
    description: string | null;
    content: string;
    defaultEnforcementLevel: RuleEnforcementLevel | null;
  }) => void;
}) {
  const [templateType, setTemplateType] = useState<IntelligenceTemplateType>(
    editingTemplate?.templateType ?? "PERSONA",
  );
  const [name, setName] = useState(editingTemplate?.name ?? "");
  const [description, setDescription] = useState(
    editingTemplate?.description ?? "",
  );
  const [enforcementLevel, setEnforcementLevel] =
    useState<RuleEnforcementLevel>(
      editingTemplate?.defaultEnforcementLevel ?? "OVERRIDABLE",
    );
  const [content, setContent] = useState(editingTemplate?.content ?? "");

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    const trimmedName = name.trim();
    const trimmedContent = content.trim();
    if (!trimmedName || !trimmedContent) return;

    onSubmit({
      templateType,
      name: trimmedName,
      description: description.trim() || null,
      content: trimmedContent,
      defaultEnforcementLevel:
        templateType === "PROJECT_RULE" ? enforcementLevel : null,
    });
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogHeader>
        <DialogTitle>
          {editingTemplate
            ? "Chỉnh sửa mẫu thư viện"
            : "Tạo mẫu Intelligence mới"}
        </DialogTitle>
        <DialogDescription>
          Mỗi mẫu hoạt động theo cơ chế Copy-on-Create: sửa hoặc xóa mẫu quản
          trị không làm thay đổi các bản sao đã tạo của user/project.
        </DialogDescription>
      </DialogHeader>
      <form onSubmit={handleSubmit}>
        <DialogBody className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2">
            <label className="block space-y-1.5 text-sm">
              <span className="font-medium">Loại mẫu</span>
              <Select
                value={templateType}
                disabled={Boolean(editingTemplate)}
                onChange={(event) =>
                  setTemplateType(
                    event.target.value as IntelligenceTemplateType,
                  )
                }
              >
                <option value="PERSONA">PERSONA (Ngữ cảnh / Vai trò)</option>
                <option value="PROJECT_RULE">
                  PROJECT_RULE (Quy tắc dự án)
                </option>
                <option value="PROJECT_SKILL">
                  PROJECT_SKILL (Kỹ năng dự án / cá nhân)
                </option>
              </Select>
            </label>

            {templateType === "PROJECT_RULE" ? (
              <label className="block space-y-1.5 text-sm">
                <span className="font-medium">Mức áp dụng mặc định</span>
                <Select
                  value={enforcementLevel}
                  onChange={(event) =>
                    setEnforcementLevel(
                      event.target.value as RuleEnforcementLevel,
                    )
                  }
                >
                  <option value="OVERRIDABLE">OVERRIDABLE (Gợi ý)</option>
                  <option value="MANDATORY">MANDATORY (Bắt buộc)</option>
                </Select>
              </label>
            ) : (
              <div className="flex items-end">
                <p className="rounded-lg border border-border bg-muted/40 px-3 py-2 text-xs text-muted-foreground">
                  Chỉ loại <span className="font-mono">PROJECT_RULE</span> dùng
                  trường <span className="font-mono">enforcement_level</span>.
                </p>
              </div>
            )}
          </div>

          <label className="block space-y-1.5 text-sm">
            <span className="font-medium">Tên mẫu</span>
            <Input
              value={name}
              onChange={(event) => setName(event.target.value)}
              placeholder="Ví dụ: Senior Backend Reviewer / No Secret Leak"
              required
            />
          </label>

          <label className="block space-y-1.5 text-sm">
            <span className="font-medium">Mô tả ngắn (tùy chọn)</span>
            <Input
              value={description}
              onChange={(event) => setDescription(event.target.value)}
              placeholder="Tóm tắt phạm vi và tình huống áp dụng..."
            />
          </label>

          <label className="block space-y-1.5 text-sm">
            <span className="font-medium">Nội dung mẫu</span>
            <Textarea
              value={content}
              onChange={(event) => setContent(event.target.value)}
              placeholder="Nhập nội dung chỉ dẫn hoặc quy tắc mẫu..."
              rows={5}
              required
            />
          </label>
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
              : editingTemplate
                ? "Lưu thay đổi"
                : "Tạo mẫu"}
          </Button>
        </DialogFooter>
      </form>
    </Dialog>
  );
}

export function AdminTemplatesPanel({
  currentUserId,
}: AdminTemplatesPanelProps) {
  const { toast } = useToast();
  const [typeFilter, setTypeFilter] = useState<IntelligenceTemplateType | "">(
    "",
  );
  const [searchTerm, setSearchTerm] = useState("");
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingTemplate, setEditingTemplate] =
    useState<IntelligenceTemplateView | null>(null);
  const [deletingTemplate, setDeletingTemplate] =
    useState<IntelligenceTemplateView | null>(null);

  const { data, isLoading, error } = useAdminTemplates(
    currentUserId,
    typeFilter || undefined,
  );

  const createMutation = useCreateAdminTemplate(currentUserId);
  const patchMutation = usePatchAdminTemplate(currentUserId);
  const deleteMutation = useDeleteAdminTemplate(currentUserId);

  const filteredTemplates = useMemo(() => {
    const list = data ?? [];
    const keyword = searchTerm.trim().toLowerCase();
    if (!keyword) return list;
    return list.filter(
      (item) =>
        item.name.toLowerCase().includes(keyword) ||
        (item.description ?? "").toLowerCase().includes(keyword) ||
        item.content.toLowerCase().includes(keyword),
    );
  }, [data, searchTerm]);

  const counts = useMemo(() => {
    const list = data ?? [];
    return {
      total: list.length,
      persona: list.filter((t) => t.templateType === "PERSONA").length,
      rule: list.filter((t) => t.templateType === "PROJECT_RULE").length,
      skill: list.filter((t) => t.templateType === "PROJECT_SKILL").length,
    };
  }, [data]);

  return (
    <div className="space-y-6">
      <Card>
        <CardHeader>
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <CardTitle>
                Thư viện mẫu Intelligence Templates (ADM-04)
              </CardTitle>
              <CardDescription>
                Quản lý mẫu dùng chung cho{" "}
                <span className="font-mono">PERSONA</span>,{" "}
                <span className="font-mono">PROJECT_RULE</span> và{" "}
                <span className="font-mono">PROJECT_SKILL</span>. Người dùng sao
                chép độc lập khi khởi tạo dự án hoặc thiết lập kỹ năng cá nhân.
              </CardDescription>
            </div>
            <Button
              onClick={() => {
                setEditingTemplate(null);
                setDialogOpen(true);
              }}
            >
              <Plus size={16} />
              Tạo mẫu mới
            </Button>
          </div>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex flex-wrap items-center gap-2">
              <Select
                aria-label="Lọc theo loại mẫu"
                value={typeFilter}
                onChange={(event) =>
                  setTypeFilter(
                    event.target.value as IntelligenceTemplateType | "",
                  )
                }
                className="w-52"
              >
                <option value="">Tất cả loại mẫu</option>
                <option value="PERSONA">PERSONA</option>
                <option value="PROJECT_RULE">PROJECT_RULE</option>
                <option value="PROJECT_SKILL">PROJECT_SKILL</option>
              </Select>

              <div className="relative w-64">
                <Search
                  size={15}
                  className="pointer-events-none absolute top-1/2 left-3 -translate-y-1/2 text-muted-foreground"
                />
                <Input
                  value={searchTerm}
                  onChange={(event) => setSearchTerm(event.target.value)}
                  placeholder="Tìm theo tên hoặc nội dung..."
                  className="pl-9"
                />
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2 text-xs">
              <Badge variant="outline">Tổng: {counts.total}</Badge>
              <Badge variant="default">Persona: {counts.persona}</Badge>
              <Badge variant="warning">Rule: {counts.rule}</Badge>
              <Badge variant="success">Skill: {counts.skill}</Badge>
            </div>
          </div>

          {isLoading ? (
            <div className="space-y-3">
              <Skeleton className="h-24 w-full rounded-xl" />
              <Skeleton className="h-24 w-full rounded-xl" />
            </div>
          ) : error ? (
            <AlertBanner
              variant="destructive"
              title="Không thể tải thư viện mẫu"
              description={getApiErrorMessage(error)}
            />
          ) : filteredTemplates.length === 0 ? (
            <EmptyState
              icon={<BookOpen size={20} />}
              title="Chưa có mẫu nào phù hợp"
              description="Tạo mẫu Persona, Project Rule hoặc Project Skill đầu tiên để người dùng sao chép nhanh."
              action={
                <Button
                  size="sm"
                  onClick={() => {
                    setEditingTemplate(null);
                    setDialogOpen(true);
                  }}
                >
                  <Plus size={16} />
                  Tạo mẫu mới
                </Button>
              }
            />
          ) : (
            <div className="space-y-3">
              {filteredTemplates.map((template) => (
                <div
                  key={template.id}
                  className="flex flex-wrap items-start justify-between gap-4 rounded-xl border border-border bg-surface p-4"
                >
                  <div className="min-w-0 flex-1 space-y-1.5">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-semibold text-foreground">
                        {template.name}
                      </span>
                      <Badge
                        variant={TEMPLATE_TYPE_VARIANTS[template.templateType]}
                      >
                        {TEMPLATE_TYPE_LABELS[template.templateType]}
                      </Badge>
                      {template.templateType === "PROJECT_RULE" &&
                      template.defaultEnforcementLevel ? (
                        <Badge
                          variant={
                            template.defaultEnforcementLevel === "MANDATORY"
                              ? "destructive"
                              : "secondary"
                          }
                        >
                          {template.defaultEnforcementLevel}
                        </Badge>
                      ) : null}
                      <span className="font-mono text-[11px] text-muted-foreground">
                        {template.id.slice(0, 8)}
                      </span>
                    </div>

                    {template.description ? (
                      <p className="text-xs text-muted-foreground">
                        {template.description}
                      </p>
                    ) : null}

                    <p className="line-clamp-3 whitespace-pre-wrap text-sm text-foreground/85">
                      {template.content}
                    </p>

                    <p className="text-[11px] text-muted-foreground">
                      Cập nhật:{" "}
                      {new Date(template.updatedAt).toLocaleString("vi-VN")}
                    </p>
                  </div>

                  <div className="flex items-center gap-1.5">
                    <Button
                      variant="ghost"
                      size="icon"
                      aria-label={`Sửa mẫu ${template.name}`}
                      onClick={() => {
                        setEditingTemplate(template);
                        setDialogOpen(true);
                      }}
                    >
                      <Pencil size={16} />
                    </Button>
                    <Button
                      variant="ghost"
                      size="icon"
                      aria-label={`Xóa mẫu ${template.name}`}
                      onClick={() => setDeletingTemplate(template)}
                    >
                      <Trash2 size={16} className="text-destructive" />
                    </Button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </CardContent>
      </Card>

      <TemplateFormDialog
        key={`${editingTemplate?.id ?? "new"}-${String(dialogOpen)}`}
        open={dialogOpen}
        onOpenChange={setDialogOpen}
        editingTemplate={editingTemplate}
        isSubmitting={createMutation.isPending || patchMutation.isPending}
        onSubmit={(values) => {
          if (editingTemplate) {
            patchMutation.mutate(
              {
                id: editingTemplate.id,
                input: {
                  name: values.name,
                  description: values.description,
                  content: values.content,
                  ...(editingTemplate.templateType === "PROJECT_RULE" &&
                  values.defaultEnforcementLevel
                    ? {
                        defaultEnforcementLevel: values.defaultEnforcementLevel,
                      }
                    : {}),
                },
              },
              {
                onSuccess: () => {
                  setDialogOpen(false);
                  toast({
                    title: "Đã cập nhật mẫu",
                    description:
                      "Bản sao đã lưu của user/project vẫn được giữ nguyên.",
                    variant: "success",
                  });
                },
                onError: (err) => {
                  toast({
                    title: "Không thể cập nhật mẫu",
                    description: getApiErrorMessage(err),
                    variant: "destructive",
                  });
                },
              },
            );
          } else {
            createMutation.mutate(
              {
                templateType: values.templateType,
                name: values.name,
                description: values.description,
                content: values.content,
                defaultEnforcementLevel: values.defaultEnforcementLevel,
              },
              {
                onSuccess: () => {
                  setDialogOpen(false);
                  toast({
                    title: "Đã tạo mẫu mới",
                    description: `${values.name} (${values.templateType})`,
                    variant: "success",
                  });
                },
                onError: (err) => {
                  toast({
                    title: "Không thể tạo mẫu",
                    description: getApiErrorMessage(err),
                    variant: "destructive",
                  });
                },
              },
            );
          }
        }}
      />

      <Dialog
        open={Boolean(deletingTemplate)}
        onOpenChange={(open) => {
          if (!open) setDeletingTemplate(null);
        }}
      >
        <DialogHeader>
          <DialogTitle>Xóa mẫu thư viện</DialogTitle>
          <DialogDescription>
            Bạn có chắc muốn xóa mẫu{" "}
            <span className="font-semibold text-foreground">
              {deletingTemplate?.name}
            </span>
            ? Các quy tắc và kỹ năng đã sao chép trước đó vào dự án/tài khoản
            người dùng sẽ vẫn được giữ nguyên.
          </DialogDescription>
        </DialogHeader>
        <DialogFooter>
          <Button
            type="button"
            variant="outline"
            onClick={() => setDeletingTemplate(null)}
            disabled={deleteMutation.isPending}
          >
            Hủy
          </Button>
          <Button
            type="button"
            variant="destructive"
            disabled={deleteMutation.isPending}
            onClick={() => {
              if (!deletingTemplate) return;
              deleteMutation.mutate(deletingTemplate.id, {
                onSuccess: () => {
                  setDeletingTemplate(null);
                  toast({ title: "Đã xóa mẫu thư viện", variant: "success" });
                },
                onError: (err) => {
                  toast({
                    title: "Không thể xóa mẫu",
                    description: getApiErrorMessage(err),
                    variant: "destructive",
                  });
                },
              });
            }}
          >
            {deleteMutation.isPending ? "Đang xóa..." : "Xóa mẫu"}
          </Button>
        </DialogFooter>
      </Dialog>
    </div>
  );
}
