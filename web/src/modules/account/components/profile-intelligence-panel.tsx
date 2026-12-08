"use client";

import { useState, type FormEvent } from "react";
import { Pencil, Plus, Sparkles, Trash2 } from "lucide-react";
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
  Switch,
  Textarea,
} from "@/components/ui";
import { getApiErrorMessage } from "@/lib/api/client";
import type { IntelligenceTemplateView } from "@/lib/api/templates.api";
import { useIntelligenceTemplates } from "@/lib/api/use-intelligence-templates";
import type {
  PersonalIntelligenceView,
  SkillView,
  ThemePreference,
  UserProfile,
} from "../api/account.api";
import {
  useCreatePersonalSkill,
  useDeletePersonalSkill,
  usePersonalIntelligence,
  useUpdatePersonalIntelligence,
  useUpdatePersonalSkill,
  useUpdateProfile,
} from "../hooks/use-account";
import { useCurrentUser } from "../hooks/use-current-user";

function ProfileForm({ profile }: { profile: UserProfile }) {
  const { toast } = useToast();
  const updateProfile = useUpdateProfile();
  const [displayName, setDisplayName] = useState(profile.displayName);
  const [themePreference, setThemePreference] = useState<ThemePreference>(
    profile.themePreference,
  );

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    const trimmed = displayName.trim();
    if (!trimmed) return;

    updateProfile.mutate(
      { displayName: trimmed, themePreference },
      {
        onSuccess: () => {
          toast({
            title: "Đã cập nhật hồ sơ",
            variant: "success",
          });
        },
        onError: (error) => {
          toast({
            title: "Không thể cập nhật hồ sơ",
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
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <CardTitle>Thông tin cá nhân</CardTitle>
            <CardDescription>{profile.email}</CardDescription>
          </div>
          <div className="flex items-center gap-2">
            <Badge variant="outline">{profile.role}</Badge>
            <Badge
              variant={profile.status === "ACTIVE" ? "success" : "destructive"}
            >
              {profile.status}
            </Badge>
          </div>
        </div>
      </CardHeader>
      <CardContent>
        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2">
            <label className="block space-y-1.5 text-sm">
              <span className="font-medium">Tên hiển thị</span>
              <Input
                value={displayName}
                onChange={(event) => setDisplayName(event.target.value)}
                placeholder="Nhập tên hiển thị"
                required
              />
            </label>
            <label className="block space-y-1.5 text-sm">
              <span className="font-medium">Giao diện ưu tiên</span>
              <Select
                value={themePreference}
                onChange={(event) =>
                  setThemePreference(event.target.value as ThemePreference)
                }
              >
                <option value="SYSTEM">Theo hệ thống (SYSTEM)</option>
                <option value="LIGHT">Sáng (LIGHT)</option>
                <option value="DARK">Tối (DARK)</option>
              </Select>
            </label>
          </div>

          <div className="flex justify-end">
            <Button type="submit" disabled={updateProfile.isPending}>
              {updateProfile.isPending ? "Đang lưu..." : "Lưu hồ sơ"}
            </Button>
          </div>
        </form>
      </CardContent>
    </Card>
  );
}

function PersonalIntelligenceForm({
  userId,
  data,
  personaTemplates,
}: {
  userId: string;
  data: PersonalIntelligenceView;
  personaTemplates: IntelligenceTemplateView[];
}) {
  const { toast } = useToast();
  const updateIntel = useUpdatePersonalIntelligence(userId);
  const [enabled, setEnabled] = useState(data.personalIntelligenceEnabled);
  const [profileText, setProfileText] = useState(
    data.personalProfileText ?? "",
  );
  const [instructions, setInstructions] = useState(
    data.personalInstructions ?? "",
  );
  const [selectedPersonaId, setSelectedPersonaId] = useState("");

  const handleSave = (event: FormEvent) => {
    event.preventDefault();
    updateIntel.mutate(
      {
        personalIntelligenceEnabled: enabled,
        personalProfileText: profileText.trim() || null,
        personalInstructions: instructions.trim() || null,
      },
      {
        onSuccess: () => {
          toast({
            title: "Đã lưu Personal Intelligence",
            variant: "success",
          });
        },
        onError: (error) => {
          toast({
            title: "Không thể lưu Personal Intelligence",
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
            <CardTitle>Personal Intelligence</CardTitle>
            <CardDescription>
              Ngữ cảnh và phong cách làm việc cá nhân dùng xuyên suốt các dự án
              khi bật công tắc.
            </CardDescription>
          </div>
          <div className="flex items-center gap-2">
            <span className="text-xs font-medium text-muted-foreground">
              {enabled ? "Đang bật" : "Đang tắt"}
            </span>
            <Switch
              aria-label="Bật tắt Personal Intelligence"
              checked={enabled}
              onCheckedChange={setEnabled}
            />
          </div>
        </div>
      </CardHeader>
      <CardContent>
        <form onSubmit={handleSave} className="space-y-4">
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
                    setInstructions(matched.content);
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
            <span className="font-medium">Hồ sơ ngữ cảnh cá nhân</span>
            <Textarea
              value={profileText}
              onChange={(event) => setProfileText(event.target.value)}
              placeholder="Ví dụ: Vai trò kỹ sư backend/frontend, stack ưu tiên, bối cảnh chuyên môn..."
              rows={3}
            />
          </label>
          <label className="block space-y-1.5 text-sm">
            <span className="font-medium">Chỉ dẫn phản hồi mặc định</span>
            <Textarea
              value={instructions}
              onChange={(event) => setInstructions(event.target.value)}
              placeholder="Ví dụ: Trả lời ngắn gọn, ưu tiên ví dụ code thực tế..."
              rows={4}
            />
          </label>
          <div className="flex justify-end">
            <Button type="submit" disabled={updateIntel.isPending}>
              {updateIntel.isPending
                ? "Đang lưu..."
                : "Lưu Personal Intelligence"}
            </Button>
          </div>
        </form>
      </CardContent>
    </Card>
  );
}

interface SkillDialogProps {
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
    sourceTemplateId: string | null;
  }) => void;
}

function SkillFormDialog({
  open,
  onOpenChange,
  editingSkill,
  skillTemplates,
  isSubmitting,
  onSubmit,
}: SkillDialogProps) {
  const [sourceTemplateId, setSourceTemplateId] = useState<string>("");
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
      sourceTemplateId: editingSkill ? null : sourceTemplateId || null,
    });
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogHeader>
        <DialogTitle>
          {editingSkill ? "Chỉnh sửa Personal Skill" : "Thêm Personal Skill"}
        </DialogTitle>
        <DialogDescription>
          Skill được nạp vào tầng cá nhân theo thứ tự ưu tiên khi Personal
          Intelligence đang bật.
        </DialogDescription>
      </DialogHeader>
      <form onSubmit={handleSubmit}>
        <DialogBody className="space-y-4">
          {!editingSkill && skillTemplates.length > 0 ? (
            <label className="block space-y-1.5 text-sm">
              <span className="font-medium">
                Chọn mẫu từ thư viện (Copy-on-Create, tùy chọn)
              </span>
              <Select
                value={sourceTemplateId}
                onChange={(event) => {
                  const id = event.target.value;
                  setSourceTemplateId(id);
                  const matched = skillTemplates.find((tpl) => tpl.id === id);
                  if (matched) {
                    setName(matched.name);
                    setDescription(matched.description ?? "");
                    setContent(matched.content);
                  }
                }}
              >
                <option value="">-- Tạo thủ công không dùng mẫu --</option>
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
                placeholder="Ví dụ: Code Review Checklist"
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
            <span className="font-medium">Mô tả ngắn</span>
            <Input
              value={description}
              onChange={(event) => setDescription(event.target.value)}
              placeholder="Tóm tắt mục đích skill (tùy chọn)"
            />
          </label>
          <label className="block space-y-1.5 text-sm">
            <span className="font-medium">Nội dung chỉ dẫn</span>
            <Textarea
              value={content}
              onChange={(event) => setContent(event.target.value)}
              placeholder="Nhập nội dung skill..."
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

export function ProfileIntelligencePanel() {
  const { toast } = useToast();
  const {
    data: profile,
    isLoading: profileLoading,
    error: profileError,
  } = useCurrentUser();
  const {
    data: intelligence,
    isLoading: intelLoading,
    error: intelError,
  } = usePersonalIntelligence(profile?.id);
  const { data: templates } = useIntelligenceTemplates(profile?.id);
  const personaTemplates = (templates ?? []).filter(
    (item) => item.templateType === "PERSONA",
  );
  const skillTemplates = (templates ?? []).filter(
    (item) => item.templateType === "PROJECT_SKILL",
  );

  const createSkill = useCreatePersonalSkill(profile?.id ?? "");
  const updateSkill = useUpdatePersonalSkill(profile?.id ?? "");
  const deleteSkill = useDeletePersonalSkill(profile?.id ?? "");

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingSkill, setEditingSkill] = useState<SkillView | null>(null);
  const [deletingSkill, setDeletingSkill] = useState<SkillView | null>(null);

  if (profileLoading || intelLoading) {
    return (
      <div className="space-y-4">
        <Skeleton className="h-44 w-full rounded-2xl" />
        <Skeleton className="h-64 w-full rounded-2xl" />
      </div>
    );
  }

  if (profileError || !profile) {
    return (
      <AlertBanner
        variant="destructive"
        title="Không thể tải thông tin tài khoản"
        description={getApiErrorMessage(profileError)}
      />
    );
  }

  const handleOpenCreate = () => {
    setEditingSkill(null);
    setDialogOpen(true);
  };

  const handleOpenEdit = (skill: SkillView) => {
    setEditingSkill(skill);
    setDialogOpen(true);
  };

  const handleToggleSkill = (skill: SkillView) => {
    updateSkill.mutate(
      {
        skillId: skill.id,
        input: { isEnabled: !skill.isEnabled },
      },
      {
        onError: (error) => {
          toast({
            title: "Không thể cập nhật trạng thái skill",
            description: getApiErrorMessage(error),
            variant: "destructive",
          });
        },
      },
    );
  };

  return (
    <div className="space-y-6">
      <ProfileForm
        key={`${profile.displayName}-${profile.themePreference}`}
        profile={profile}
      />

      {intelError ? (
        <AlertBanner
          variant="destructive"
          title="Không thể tải Personal Intelligence"
          description={getApiErrorMessage(intelError)}
        />
      ) : intelligence ? (
        <>
          <PersonalIntelligenceForm
            key={`${intelligence.personalIntelligenceEnabled}-${intelligence.personalProfileText ?? ""}-${intelligence.personalInstructions ?? ""}`}
            userId={profile.id}
            data={intelligence}
            personaTemplates={personaTemplates}
          />

          <Card>
            <CardHeader>
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  <CardTitle>Personal Skills</CardTitle>
                  <CardDescription>
                    Các bộ kỹ năng cá nhân áp dụng khi trò chuyện với AI.
                  </CardDescription>
                </div>
                <Button size="sm" onClick={handleOpenCreate}>
                  <Plus size={16} />
                  Thêm skill
                </Button>
              </div>
            </CardHeader>
            <CardContent>
              {intelligence.personalSkills.length === 0 ? (
                <EmptyState
                  icon={<Sparkles size={20} />}
                  title="Chưa có Personal Skill nào"
                  description="Tạo skill đầu tiên để tái sử dụng quy trình hoặc chuẩn đầu ra yêu thích."
                  action={
                    <Button size="sm" onClick={handleOpenCreate}>
                      <Plus size={16} />
                      Tạo Personal Skill
                    </Button>
                  }
                />
              ) : (
                <div className="space-y-3">
                  {intelligence.personalSkills.map((skill) => (
                    <div
                      key={skill.id}
                      className="flex flex-wrap items-start justify-between gap-3 rounded-xl border border-border p-4"
                    >
                      <div className="min-w-0 flex-1 space-y-1">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="font-semibold">{skill.name}</span>
                          <Badge variant="secondary">
                            Priority {skill.priority}
                          </Badge>
                          <Badge
                            variant={skill.isEnabled ? "success" : "outline"}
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
                          aria-label={`Bật tắt ${skill.name}`}
                          checked={skill.isEnabled}
                          disabled={updateSkill.isPending}
                          onCheckedChange={() => handleToggleSkill(skill)}
                        />
                        <Button
                          variant="ghost"
                          size="icon"
                          aria-label={`Sửa ${skill.name}`}
                          onClick={() => handleOpenEdit(skill)}
                        >
                          <Pencil size={16} />
                        </Button>
                        <Button
                          variant="ghost"
                          size="icon"
                          aria-label={`Xóa ${skill.name}`}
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
        </>
      ) : null}

      <SkillFormDialog
        key={`${editingSkill?.id ?? "new"}-${String(dialogOpen)}`}
        open={dialogOpen}
        onOpenChange={setDialogOpen}
        editingSkill={editingSkill}
        skillTemplates={skillTemplates}
        isSubmitting={createSkill.isPending || updateSkill.isPending}
        onSubmit={(values) => {
          if (editingSkill) {
            updateSkill.mutate(
              {
                skillId: editingSkill.id,
                input: {
                  name: values.name,
                  description: values.description,
                  content: values.content,
                  priority: values.priority,
                  isEnabled: values.isEnabled,
                },
              },
              {
                onSuccess: () => {
                  setDialogOpen(false);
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
            createSkill.mutate(
              {
                name: values.name,
                description: values.description,
                content: values.content,
                priority: values.priority,
                isEnabled: values.isEnabled,
                sourceTemplateId: values.sourceTemplateId,
              },
              {
                onSuccess: () => {
                  setDialogOpen(false);
                  toast({ title: "Đã tạo skill mới", variant: "success" });
                },
                onError: (error) => {
                  toast({
                    title: "Không thể tạo skill",
                    description: getApiErrorMessage(error),
                    variant: "destructive",
                  });
                },
              },
            );
          }
        }}
      />

      <Dialog
        open={Boolean(deletingSkill)}
        onOpenChange={(open) => {
          if (!open) setDeletingSkill(null);
        }}
      >
        <DialogHeader>
          <DialogTitle>Xóa Personal Skill</DialogTitle>
          <DialogDescription>
            Bạn có chắc muốn xóa skill{" "}
            <span className="font-semibold text-foreground">
              {deletingSkill?.name}
            </span>
            ? Hành động này không thể hoàn tác.
          </DialogDescription>
        </DialogHeader>
        <DialogFooter>
          <Button
            variant="outline"
            onClick={() => setDeletingSkill(null)}
            disabled={deleteSkill.isPending}
          >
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
            {deleteSkill.isPending ? "Đang xóa..." : "Xóa skill"}
          </Button>
        </DialogFooter>
      </Dialog>
    </div>
  );
}
