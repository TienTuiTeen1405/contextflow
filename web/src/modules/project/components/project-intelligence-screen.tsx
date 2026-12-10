"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { ExportButton } from "@/modules/export";
import { ProjectDeletionDialog } from "./project-deletion-dialog";
import { useState, type FormEvent } from "react";
import {
  ArrowLeft,
  Pencil,
  Plus,
  Shield,
  Sparkles,
  Trash2,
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
  Switch,
  Textarea,
} from "@/components/ui";
import { getApiErrorMessage } from "@/lib/api/client";
import type { IntelligenceTemplateView } from "@/lib/api/templates.api";
import { useIntelligenceTemplates } from "@/lib/api/use-intelligence-templates";
import { ROUTES } from "@/lib/routes";
import { useCurrentUser } from "@/modules/account";
import type {
  ProjectIntelligenceView,
  ProjectRuleView,
  RuleEnforcementLevel,
  SkillView,
} from "../api/project.api";
import {
  useCreateProjectRule,
  useCreateProjectSkill,
  useDeleteProjectRule,
  useDeleteProjectSkill,
  useProjectIntelligence,
  useUpdateProjectIntelligence,
  useUpdateProjectRule,
  useUpdateProjectSkill,
} from "../hooks/use-project-intelligence";
import { useProject } from "../hooks/use-projects";

export interface ProjectIntelligenceScreenProps {
  projectId: string;
}

function ProjectIntelligenceForm({
  userId,
  projectId,
  data,
  personaTemplates,
}: {
  userId: string;
  projectId: string;
  data: ProjectIntelligenceView;
  personaTemplates: IntelligenceTemplateView[];
}) {
  const { toast } = useToast();
  const updateIntel = useUpdateProjectIntelligence(userId, projectId);
  const [enabled, setEnabled] = useState(data.projectIntelligenceEnabled);
  const [info, setInfo] = useState(data.projectInformation ?? "");
  const [selectedPersonaId, setSelectedPersonaId] = useState("");

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    updateIntel.mutate(
      {
        projectIntelligenceEnabled: enabled,
        projectInformation: info.trim() || null,
      },
      {
        onSuccess: () => {
          toast({
            title: "Đã lưu Project Intelligence",
            variant: "success",
          });
        },
        onError: (error) => {
          toast({
            title: "Không thể lưu Project Intelligence",
            description: getApiErrorMessage(error),
            variant: "destructive",
          });
        },
      },
    );
  };

  return (
    <Card>
      <CardHeader>
        <div className="flex items-center justify-between gap-4">
          <div>
            <CardTitle>Thông tin &amp; công tắc Project Intelligence</CardTitle>
            <CardDescription>
              Ngữ cảnh kiến trúc, mục tiêu và ràng buộc chung cho toàn bộ hội
              thoại trong dự án.
            </CardDescription>
          </div>
          <div className="flex items-center gap-2">
            <span className="text-xs font-medium text-muted-foreground">
              {enabled ? "Đang bật" : "Đang tắt"}
            </span>
            <Switch
              aria-label="Bật tắt Project Intelligence"
              checked={enabled}
              onCheckedChange={setEnabled}
            />
          </div>
        </div>
      </CardHeader>
      <CardContent>
        <form onSubmit={handleSubmit} className="space-y-4">
          {personaTemplates.length > 0 ? (
            <label className="block space-y-1.5 text-sm">
              <span className="font-medium">
                Điền nhanh từ mẫu Persona (tùy chọn)
              </span>
              <Select
                value={selectedPersonaId}
                onChange={(event) => {
                  const id = event.target.value;
                  setSelectedPersonaId(id);
                  const matched = personaTemplates.find((tpl) => tpl.id === id);
                  if (matched) {
                    setInfo(matched.content);
                  }
                }}
              >
                <option value="">-- Chọn mẫu Persona để sao chép --</option>
                {personaTemplates.map((tpl) => (
                  <option key={tpl.id} value={tpl.id}>
                    {tpl.name}
                  </option>
                ))}
              </Select>
            </label>
          ) : null}
          <label className="block space-y-1.5 text-sm">
            <span className="font-medium">Thông tin nền dự án</span>
            <Textarea
              value={info}
              onChange={(event) => setInfo(event.target.value)}
              placeholder="Mô tả kiến trúc, ngôn ngữ, quy ước kỹ thuật hoặc bối cảnh nghiệp vụ..."
              rows={4}
            />
          </label>
          <div className="flex justify-end">
            <Button type="submit" disabled={updateIntel.isPending}>
              {updateIntel.isPending
                ? "Đang lưu..."
                : "Lưu Project Intelligence"}
            </Button>
          </div>
        </form>
      </CardContent>
    </Card>
  );
}

function RuleFormDialog({
  open,
  onOpenChange,
  editingRule,
  ruleTemplates,
  isSubmitting,
  onSubmit,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  editingRule: ProjectRuleView | null;
  ruleTemplates: IntelligenceTemplateView[];
  isSubmitting: boolean;
  onSubmit: (values: {
    name: string;
    content: string;
    enforcementLevel: RuleEnforcementLevel;
    priority: number;
    isEnabled: boolean;
  }) => void;
}) {
  const [selectedTemplateId, setSelectedTemplateId] = useState("");
  const [name, setName] = useState(editingRule?.name ?? "");
  const [content, setContent] = useState(editingRule?.content ?? "");
  const [enforcementLevel, setEnforcementLevel] =
    useState<RuleEnforcementLevel>(
      editingRule?.enforcementLevel ?? "OVERRIDABLE",
    );
  const [priority, setPriority] = useState(
    String(editingRule?.priority ?? 100),
  );
  const [isEnabled, setIsEnabled] = useState(editingRule?.isEnabled ?? true);

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    const parsedPriority = Number.parseInt(priority, 10);
    onSubmit({
      name: name.trim(),
      content: content.trim(),
      enforcementLevel,
      priority: Number.isFinite(parsedPriority) ? parsedPriority : 100,
      isEnabled,
    });
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogHeader>
        <DialogTitle>
          {editingRule ? "Chỉnh sửa Project Rule" : "Thêm Project Rule"}
        </DialogTitle>
        <DialogDescription>
          Rule MANDATORY luôn được ưu tiên tuyệt đối trong prompt gửi tới AI.
        </DialogDescription>
      </DialogHeader>
      <form onSubmit={handleSubmit}>
        <DialogBody className="space-y-4">
          {!editingRule && ruleTemplates.length > 0 ? (
            <label className="block space-y-1.5 text-sm">
              <span className="font-medium">
                Điền nhanh từ mẫu Rule (tùy chọn)
              </span>
              <Select
                value={selectedTemplateId}
                onChange={(event) => {
                  const id = event.target.value;
                  setSelectedTemplateId(id);
                  const matched = ruleTemplates.find((tpl) => tpl.id === id);
                  if (matched) {
                    setName(matched.name);
                    setContent(matched.content);
                    if (matched.defaultEnforcementLevel) {
                      setEnforcementLevel(matched.defaultEnforcementLevel);
                    }
                  }
                }}
              >
                <option value="">-- Chọn mẫu Project Rule --</option>
                {ruleTemplates.map((tpl) => (
                  <option key={tpl.id} value={tpl.id}>
                    {tpl.name}
                    {tpl.defaultEnforcementLevel
                      ? ` (${tpl.defaultEnforcementLevel})`
                      : ""}
                  </option>
                ))}
              </Select>
            </label>
          ) : null}
          <label className="block space-y-1.5 text-sm">
            <span className="font-medium">Tên rule</span>
            <Input
              value={name}
              onChange={(event) => setName(event.target.value)}
              placeholder="Ví dụ: Không lộ secret hoặc raw SQL"
              required
            />
          </label>
          <div className="grid gap-4 sm:grid-cols-2">
            <label className="block space-y-1.5 text-sm">
              <span className="font-medium">Mức áp dụng</span>
              <Select
                value={enforcementLevel}
                onChange={(event) =>
                  setEnforcementLevel(
                    event.target.value as RuleEnforcementLevel,
                  )
                }
              >
                <option value="MANDATORY">MANDATORY (Bắt buộc)</option>
                <option value="OVERRIDABLE">OVERRIDABLE (Gợi ý)</option>
              </Select>
            </label>
            <label className="block space-y-1.5 text-sm">
              <span className="font-medium">Độ ưu tiên</span>
              <Input
                type="number"
                value={priority}
                onChange={(event) => setPriority(event.target.value)}
                min={0}
                max={1000}
              />
            </label>
          </div>
          <label className="block space-y-1.5 text-sm">
            <span className="font-medium">Nội dung quy tắc</span>
            <Textarea
              value={content}
              onChange={(event) => setContent(event.target.value)}
              rows={4}
              required
            />
          </label>
          <div className="flex items-center justify-between rounded-xl border border-border px-3 py-2.5">
            <span className="text-sm font-medium">Kích hoạt rule</span>
            <Switch
              aria-label="Kích hoạt rule"
              checked={isEnabled}
              onCheckedChange={setIsEnabled}
            />
          </div>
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
            {isSubmitting ? "Đang lưu..." : editingRule ? "Cập nhật" : "Tạo"}
          </Button>
        </DialogFooter>
      </form>
    </Dialog>
  );
}

function ProjectSkillFormDialog({
  open,
  onOpenChange,
  editingSkill,
  skillTemplates,
  isSubmitting,
  onSubmit,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  editingSkill: SkillView | null;
  skillTemplates: IntelligenceTemplateView[];
  isSubmitting: boolean;
  onSubmit: (values: {
    name: string;
    description: string | null;
    content: string;
    priority: number;
    isEnabled: boolean;
  }) => void;
}) {
  const [selectedTemplateId, setSelectedTemplateId] = useState("");
  const [name, setName] = useState(editingSkill?.name ?? "");
  const [description, setDescription] = useState(
    editingSkill?.description ?? "",
  );
  const [content, setContent] = useState(editingSkill?.content ?? "");
  const [priority, setPriority] = useState(
    String(editingSkill?.priority ?? 100),
  );
  const [isEnabled, setIsEnabled] = useState(editingSkill?.isEnabled ?? true);

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    const parsedPriority = Number.parseInt(priority, 10);
    onSubmit({
      name: name.trim(),
      description: description.trim() || null,
      content: content.trim(),
      priority: Number.isFinite(parsedPriority) ? parsedPriority : 100,
      isEnabled,
    });
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogHeader>
        <DialogTitle>
          {editingSkill ? "Chỉnh sửa Project Skill" : "Thêm Project Skill"}
        </DialogTitle>
        <DialogDescription>
          Skill dùng riêng trong phạm vi dự án này.
        </DialogDescription>
      </DialogHeader>
      <form onSubmit={handleSubmit}>
        <DialogBody className="space-y-4">
          {!editingSkill && skillTemplates.length > 0 ? (
            <label className="block space-y-1.5 text-sm">
              <span className="font-medium">
                Điền nhanh từ mẫu Skill (tùy chọn)
              </span>
              <Select
                value={selectedTemplateId}
                onChange={(event) => {
                  const id = event.target.value;
                  setSelectedTemplateId(id);
                  const matched = skillTemplates.find((tpl) => tpl.id === id);
                  if (matched) {
                    setName(matched.name);
                    setDescription(matched.description ?? "");
                    setContent(matched.content);
                  }
                }}
              >
                <option value="">-- Chọn mẫu Project Skill --</option>
                {skillTemplates.map((tpl) => (
                  <option key={tpl.id} value={tpl.id}>
                    {tpl.name}
                  </option>
                ))}
              </Select>
            </label>
          ) : null}
          <div className="grid gap-4 sm:grid-cols-3">
            <label className="block space-y-1.5 text-sm sm:col-span-2">
              <span className="font-medium">Tên skill</span>
              <Input
                value={name}
                onChange={(event) => setName(event.target.value)}
                required
              />
            </label>
            <label className="block space-y-1.5 text-sm">
              <span className="font-medium">Độ ưu tiên</span>
              <Input
                type="number"
                value={priority}
                onChange={(event) => setPriority(event.target.value)}
                min={0}
                max={1000}
              />
            </label>
          </div>
          <label className="block space-y-1.5 text-sm">
            <span className="font-medium">Mô tả</span>
            <Input
              value={description}
              onChange={(event) => setDescription(event.target.value)}
              placeholder="Mô tả ngắn (tùy chọn)"
            />
          </label>
          <label className="block space-y-1.5 text-sm">
            <span className="font-medium">Nội dung</span>
            <Textarea
              value={content}
              onChange={(event) => setContent(event.target.value)}
              rows={4}
              required
            />
          </label>
          <div className="flex items-center justify-between rounded-xl border border-border px-3 py-2.5">
            <span className="text-sm font-medium">Kích hoạt skill</span>
            <Switch
              aria-label="Kích hoạt skill"
              checked={isEnabled}
              onCheckedChange={setIsEnabled}
            />
          </div>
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
            {isSubmitting ? "Đang lưu..." : editingSkill ? "Cập nhật" : "Tạo"}
          </Button>
        </DialogFooter>
      </form>
    </Dialog>
  );
}

export function ProjectIntelligenceScreen({
  projectId,
}: ProjectIntelligenceScreenProps) {
  const { toast } = useToast();
  const { data: user, isLoading: userLoading } = useCurrentUser();
  const userId = user?.id ?? "";

  const { data: project, isLoading: projectLoading } = useProject(
    user?.id,
    projectId,
  );
  const {
    data: intelligence,
    isLoading: intelLoading,
    error: intelError,
  } = useProjectIntelligence(user?.id, projectId);
  const { data: templates } = useIntelligenceTemplates(user?.id);
  const personaTemplates = (templates ?? []).filter(
    (item) => item.templateType === "PERSONA",
  );
  const ruleTemplates = (templates ?? []).filter(
    (item) => item.templateType === "PROJECT_RULE",
  );
  const skillTemplates = (templates ?? []).filter(
    (item) => item.templateType === "PROJECT_SKILL",
  );

  const createRule = useCreateProjectRule(userId, projectId);
  const updateRule = useUpdateProjectRule(userId, projectId);
  const deleteRule = useDeleteProjectRule(userId, projectId);

  const createSkill = useCreateProjectSkill(userId, projectId);
  const updateSkill = useUpdateProjectSkill(userId, projectId);
  const deleteSkill = useDeleteProjectSkill(userId, projectId);

  const router = useRouter();
  const [deleteProjectOpen, setDeleteProjectOpen] = useState(false);
  const [ruleDialogOpen, setRuleDialogOpen] = useState(false);
  const [editingRule, setEditingRule] = useState<ProjectRuleView | null>(null);
  const [deletingRule, setDeletingRule] = useState<ProjectRuleView | null>(
    null,
  );

  const [skillDialogOpen, setSkillDialogOpen] = useState(false);
  const [editingSkill, setEditingSkill] = useState<SkillView | null>(null);
  const [deletingSkill, setDeletingSkill] = useState<SkillView | null>(null);

  if (userLoading || projectLoading || intelLoading) {
    return (
      <div className="mx-auto max-w-4xl space-y-4 px-6 py-8">
        <Skeleton className="h-10 w-60" />
        <Skeleton className="h-48 rounded-2xl" />
        <Skeleton className="h-64 rounded-2xl" />
      </div>
    );
  }

  if (intelError || !intelligence) {
    return (
      <div className="mx-auto max-w-4xl px-6 py-8">
        <AlertBanner
          variant="destructive"
          title="Không thể tải Project Intelligence"
          description={getApiErrorMessage(intelError)}
        />
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-4xl space-y-6 px-6 py-8">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <Link
            href={ROUTES.projectWorkspace(projectId)}
            className={buttonVariants({ variant: "ghost", size: "sm" })}
          >
            <ArrowLeft size={16} />
            Quay lại Workspace
          </Link>
          <h1 className="mt-2 text-2xl font-semibold">
            Project Intelligence {project ? `— ${project.name}` : ""}
          </h1>
        </div>
      </div>

      {project && project.status !== "DELETING" && (
        <div className="flex flex-wrap items-center gap-2">
          <ExportButton
            userId={userId}
            targets={[
              { exportScope: "PROJECT_ARCHIVE", projectId },
              { exportScope: "PROJECT_CONFIGURATION", projectId },
            ]}
          />
          <Button
            variant="outline"
            size="sm"
            onClick={() => setDeleteProjectOpen(true)}
          >
            Xóa project
          </Button>
        </div>
      )}
      {deleteProjectOpen && (
        <ProjectDeletionDialog
          userId={userId}
          projectId={projectId}
          onClose={() => setDeleteProjectOpen(false)}
          onDeleted={() => router.replace(ROUTES.projects)}
        />
      )}
      <ProjectIntelligenceForm
        key={`${intelligence.projectIntelligenceEnabled}-${intelligence.projectInformation ?? ""}`}
        userId={userId}
        projectId={projectId}
        data={intelligence}
        personaTemplates={personaTemplates}
      />

      <Card>
        <CardHeader>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <CardTitle>Project Rules</CardTitle>
              <CardDescription>
                Các quy tắc bắt buộc hoặc gợi ý trong dự án này.
              </CardDescription>
            </div>
            <Button
              size="sm"
              onClick={() => {
                setEditingRule(null);
                setRuleDialogOpen(true);
              }}
            >
              <Plus size={16} />
              Thêm rule
            </Button>
          </div>
        </CardHeader>
        <CardContent>
          {intelligence.rules.length === 0 ? (
            <EmptyState
              icon={<Shield size={20} />}
              title="Chưa có Project Rule nào"
              description="Thêm rule để ràng buộc phong cách, tiêu chuẩn bảo mật hoặc kiến trúc cho dự án."
            />
          ) : (
            <div className="space-y-3">
              {intelligence.rules.map((rule) => (
                <div
                  key={rule.id}
                  className="flex flex-wrap items-start justify-between gap-3 rounded-xl border border-border p-4"
                >
                  <div className="min-w-0 flex-1 space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-semibold">{rule.name}</span>
                      <Badge
                        variant={
                          rule.enforcementLevel === "MANDATORY"
                            ? "destructive"
                            : "secondary"
                        }
                      >
                        {rule.enforcementLevel}
                      </Badge>
                      <Badge variant="outline">Priority {rule.priority}</Badge>
                    </div>
                    <p className="line-clamp-2 text-sm text-foreground/85">
                      {rule.content}
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    <Switch
                      aria-label={`Bật tắt rule ${rule.name}`}
                      checked={rule.isEnabled}
                      onCheckedChange={() =>
                        updateRule.mutate({
                          ruleId: rule.id,
                          input: { isEnabled: !rule.isEnabled },
                        })
                      }
                    />
                    <Button
                      variant="ghost"
                      size="icon"
                      aria-label={`Sửa rule ${rule.name}`}
                      onClick={() => {
                        setEditingRule(rule);
                        setRuleDialogOpen(true);
                      }}
                    >
                      <Pencil size={16} />
                    </Button>
                    <Button
                      variant="ghost"
                      size="icon"
                      aria-label={`Xóa rule ${rule.name}`}
                      onClick={() => setDeletingRule(rule)}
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

      <Card>
        <CardHeader>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <CardTitle>Project Skills</CardTitle>
              <CardDescription>
                Các bộ kỹ năng dùng chung cho mọi hội thoại trong dự án.
              </CardDescription>
            </div>
            <Button
              size="sm"
              onClick={() => {
                setEditingSkill(null);
                setSkillDialogOpen(true);
              }}
            >
              <Plus size={16} />
              Thêm skill
            </Button>
          </div>
        </CardHeader>
        <CardContent>
          {intelligence.skills.length === 0 ? (
            <EmptyState
              icon={<Sparkles size={20} />}
              title="Chưa có Project Skill nào"
              description="Thêm skill chuyên biệt cho domain của dự án."
            />
          ) : (
            <div className="space-y-3">
              {intelligence.skills.map((skill) => (
                <div
                  key={skill.id}
                  className="flex flex-wrap items-start justify-between gap-3 rounded-xl border border-border p-4"
                >
                  <div className="min-w-0 flex-1 space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-semibold">{skill.name}</span>
                      <Badge variant="outline">Priority {skill.priority}</Badge>
                      <Badge
                        variant={skill.isEnabled ? "success" : "secondary"}
                      >
                        {skill.isEnabled ? "Enabled" : "Disabled"}
                      </Badge>
                    </div>
                    {skill.description ? (
                      <p className="text-xs text-muted-foreground">
                        {skill.description}
                      </p>
                    ) : null}
                    <p className="line-clamp-2 text-sm text-foreground/85">
                      {skill.content}
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    <Switch
                      aria-label={`Bật tắt skill ${skill.name}`}
                      checked={skill.isEnabled}
                      onCheckedChange={() =>
                        updateSkill.mutate({
                          skillId: skill.id,
                          input: { isEnabled: !skill.isEnabled },
                        })
                      }
                    />
                    <Button
                      variant="ghost"
                      size="icon"
                      aria-label={`Sửa skill ${skill.name}`}
                      onClick={() => {
                        setEditingSkill(skill);
                        setSkillDialogOpen(true);
                      }}
                    >
                      <Pencil size={16} />
                    </Button>
                    <Button
                      variant="ghost"
                      size="icon"
                      aria-label={`Xóa skill ${skill.name}`}
                      onClick={() => setDeletingSkill(skill)}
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

      <RuleFormDialog
        key={`${editingRule?.id ?? "new-rule"}-${String(ruleDialogOpen)}`}
        open={ruleDialogOpen}
        onOpenChange={setRuleDialogOpen}
        editingRule={editingRule}
        ruleTemplates={ruleTemplates}
        isSubmitting={createRule.isPending || updateRule.isPending}
        onSubmit={(values) => {
          if (editingRule) {
            updateRule.mutate(
              { ruleId: editingRule.id, input: values },
              {
                onSuccess: () => {
                  setRuleDialogOpen(false);
                  toast({ title: "Đã cập nhật rule", variant: "success" });
                },
                onError: (error) => {
                  toast({
                    title: "Không thể cập nhật rule",
                    description: getApiErrorMessage(error),
                    variant: "destructive",
                  });
                },
              },
            );
          } else {
            createRule.mutate(values, {
              onSuccess: () => {
                setRuleDialogOpen(false);
                toast({ title: "Đã tạo rule mới", variant: "success" });
              },
              onError: (error) => {
                toast({
                  title: "Không thể tạo rule",
                  description: getApiErrorMessage(error),
                  variant: "destructive",
                });
              },
            });
          }
        }}
      />

      <ProjectSkillFormDialog
        key={`${editingSkill?.id ?? "new-skill"}-${String(skillDialogOpen)}`}
        open={skillDialogOpen}
        onOpenChange={setSkillDialogOpen}
        editingSkill={editingSkill}
        skillTemplates={skillTemplates}
        isSubmitting={createSkill.isPending || updateSkill.isPending}
        onSubmit={(values) => {
          if (editingSkill) {
            updateSkill.mutate(
              { skillId: editingSkill.id, input: values },
              {
                onSuccess: () => {
                  setSkillDialogOpen(false);
                  toast({ title: "Đã cập nhật skill", variant: "success" });
                },
                onError: (error) => {
                  toast({
                    title: "Không thể cập nhật skill",
                    description: getApiErrorMessage(error),
                    variant: "destructive",
                  });
                },
              },
            );
          } else {
            createSkill.mutate(values, {
              onSuccess: () => {
                setSkillDialogOpen(false);
                toast({ title: "Đã tạo skill mới", variant: "success" });
              },
              onError: (error) => {
                toast({
                  title: "Không thể tạo skill",
                  description: getApiErrorMessage(error),
                  variant: "destructive",
                });
              },
            });
          }
        }}
      />

      <Dialog
        open={Boolean(deletingRule)}
        onOpenChange={(open) => {
          if (!open) setDeletingRule(null);
        }}
      >
        <DialogHeader>
          <DialogTitle>Xóa Project Rule</DialogTitle>
          <DialogDescription>
            Xác nhận xóa rule{" "}
            <span className="font-semibold text-foreground">
              {deletingRule?.name}
            </span>
            ?
          </DialogDescription>
        </DialogHeader>
        <DialogFooter>
          <Button variant="outline" onClick={() => setDeletingRule(null)}>
            Hủy
          </Button>
          <Button
            variant="destructive"
            disabled={deleteRule.isPending}
            onClick={() => {
              if (!deletingRule) return;
              deleteRule.mutate(deletingRule.id, {
                onSuccess: () => {
                  setDeletingRule(null);
                  toast({ title: "Đã xóa rule", variant: "success" });
                },
                onError: (error) => {
                  toast({
                    title: "Không thể xóa rule",
                    description: getApiErrorMessage(error),
                    variant: "destructive",
                  });
                },
              });
            }}
          >
            Xóa rule
          </Button>
        </DialogFooter>
      </Dialog>

      <Dialog
        open={Boolean(deletingSkill)}
        onOpenChange={(open) => {
          if (!open) setDeletingSkill(null);
        }}
      >
        <DialogHeader>
          <DialogTitle>Xóa Project Skill</DialogTitle>
          <DialogDescription>
            Xác nhận xóa skill{" "}
            <span className="font-semibold text-foreground">
              {deletingSkill?.name}
            </span>
            ?
          </DialogDescription>
        </DialogHeader>
        <DialogFooter>
          <Button variant="outline" onClick={() => setDeletingSkill(null)}>
            Hủy
          </Button>
          <Button
            variant="destructive"
            disabled={deleteSkill.isPending}
            onClick={() => {
              if (!deletingSkill) return;
              deleteSkill.mutate(deletingSkill.id, {
                onSuccess: () => {
                  setDeletingSkill(null);
                  toast({ title: "Đã xóa skill", variant: "success" });
                },
                onError: (error) => {
                  toast({
                    title: "Không thể xóa skill",
                    description: getApiErrorMessage(error),
                    variant: "destructive",
                  });
                },
              });
            }}
          >
            Xóa skill
          </Button>
        </DialogFooter>
      </Dialog>
    </div>
  );
}
