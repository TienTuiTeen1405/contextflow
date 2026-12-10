"use client";

import { useState, type FormEvent } from "react";
import { CheckCircle2, Code2, Plus } from "lucide-react";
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
import type { PromptTaskType } from "../api/admin.api";
import {
  useActivateAdminPromptTemplate,
  useAdminPromptTemplates,
  useCreateAdminPromptTemplate,
} from "../hooks/use-admin";

export interface AdminPromptsPanelProps {
  currentUserId: string;
}

const PROMPT_TASK_OPTIONS: ReadonlyArray<{
  value: PromptTaskType;
  label: string;
}> = [
  { value: "CHAT_MAIN", label: "CHAT_MAIN — Chat nhánh chính" },
  { value: "CHAT_SUB_BRANCH", label: "CHAT_SUB_BRANCH — Chat nhánh phụ" },
  {
    value: "MAIN_STAGE_CONDENSATION",
    label: "MAIN_STAGE_CONDENSATION — Cô đọng Main Stage",
  },
  {
    value: "CONVERSATION_CONDENSATION",
    label: "CONVERSATION_CONDENSATION — Cô đọng hội thoại",
  },
  {
    value: "SUB_BRANCH_CHERRY_PICK_CONDENSE",
    label: "SUB_BRANCH_CHERRY_PICK_CONDENSE — Cô đọng chọn lọc nhánh phụ",
  },
  {
    value: "SUB_BRANCH_CONDENSE_ALL",
    label: "SUB_BRANCH_CONDENSE_ALL — Cô đọng toàn bộ nhánh phụ",
  },
  {
    value: "CHAPTER_TOPIC_DETECTION",
    label: "CHAPTER_TOPIC_DETECTION — Tách chủ đề chương",
  },
  {
    value: "CHAPTER_SUMMARY_GENERATION",
    label: "CHAPTER_SUMMARY_GENERATION — Tóm tắt chương",
  },
];

function CreatePromptDialog({
  open,
  onOpenChange,
  defaultTaskType,
  isSubmitting,
  onSubmit,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  defaultTaskType: PromptTaskType;
  isSubmitting: boolean;
  onSubmit: (values: {
    taskType: PromptTaskType;
    name: string;
    templateBody: string;
  }) => void;
}) {
  const [taskType, setTaskType] = useState<PromptTaskType>(defaultTaskType);
  const [name, setName] = useState("");
  const [templateBody, setTemplateBody] = useState("");

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    const trimmedName = name.trim();
    if (!trimmedName || !templateBody.trim()) return;
    onSubmit({ taskType, name: trimmedName, templateBody });
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogHeader>
        <DialogTitle>Tạo phiên bản Prompt AI mới</DialogTitle>
        <DialogDescription>
          Phiên bản mới tự động tăng <span className="font-mono">version</span>{" "}
          và khởi tạo ở trạng thái bản nháp. Bạn có thể kích hoạt ngay sau khi
          kiểm tra.
        </DialogDescription>
      </DialogHeader>
      <form onSubmit={handleSubmit}>
        <DialogBody className="space-y-4">
          <label className="block space-y-1.5 text-sm">
            <span className="font-medium">Tác vụ áp dụng</span>
            <Select
              value={taskType}
              onChange={(event) =>
                setTaskType(event.target.value as PromptTaskType)
              }
            >
              {PROMPT_TASK_OPTIONS.map((option) => (
                <option key={option.value} value={option.value}>
                  {option.label}
                </option>
              ))}
            </Select>
          </label>

          <label className="block space-y-1.5 text-sm">
            <span className="font-medium">Tên phiên bản</span>
            <Input
              value={name}
              onChange={(event) => setName(event.target.value)}
              placeholder="Ví dụ: Grounded Strict v2"
              required
            />
          </label>

          <label className="block space-y-1.5 text-sm">
            <span className="font-medium">
              Nội dung platform_policy (Block A)
            </span>
            <Textarea
              value={templateBody}
              onChange={(event) => setTemplateBody(event.target.value)}
              placeholder="Nhập chỉ dẫn nền tảng cho tác vụ..."
              rows={6}
              className="font-mono text-xs"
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
            {isSubmitting ? "Đang tạo..." : "Tạo bản nháp"}
          </Button>
        </DialogFooter>
      </form>
    </Dialog>
  );
}

export function AdminPromptsPanel({ currentUserId }: AdminPromptsPanelProps) {
  const { toast } = useToast();
  const [taskFilter, setTaskFilter] = useState<PromptTaskType | "">("");
  const [dialogOpen, setDialogOpen] = useState(false);

  const { data, isLoading, error } = useAdminPromptTemplates(
    currentUserId,
    taskFilter || undefined,
  );
  const createMutation = useCreateAdminPromptTemplate(currentUserId);
  const activateMutation = useActivateAdminPromptTemplate(currentUserId);

  const templates = data ?? [];
  const activeCount = templates.filter((item) => item.isActive).length;

  return (
    <div className="space-y-6">
      <Card>
        <CardHeader>
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <CardTitle>Quản lý Mẫu Prompt AI (ADM-05)</CardTitle>
              <CardDescription>
                Quản lý phiên bản <span className="font-mono">Block A</span> cho
                8 tác vụ sinh văn bản. Mỗi{" "}
                <span className="font-mono">taskType</span> chỉ kích hoạt tối đa
                1 phiên bản tại một thời điểm; đổi mẫu không làm thay đổi lịch
                sử đã sinh.
              </CardDescription>
            </div>
            <Button onClick={() => setDialogOpen(true)}>
              <Plus size={16} />
              Tạo phiên bản mới
            </Button>
          </div>
        </CardHeader>

        <CardContent className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <Select
              aria-label="Lọc theo tác vụ AI"
              value={taskFilter}
              onChange={(event) =>
                setTaskFilter(event.target.value as PromptTaskType | "")
              }
              className="w-80"
            >
              <option value="">Tất cả tác vụ (8)</option>
              {PROMPT_TASK_OPTIONS.map((option) => (
                <option key={option.value} value={option.value}>
                  {option.label}
                </option>
              ))}
            </Select>

            <div className="flex items-center gap-2 text-xs">
              <Badge variant="outline">Phiên bản: {templates.length}</Badge>
              <Badge variant="success">Đang kích hoạt: {activeCount}</Badge>
            </div>
          </div>

          {isLoading ? (
            <div className="space-y-3">
              <Skeleton className="h-28 w-full rounded-xl" />
              <Skeleton className="h-28 w-full rounded-xl" />
            </div>
          ) : error ? (
            <AlertBanner
              variant="destructive"
              title="Không thể tải danh sách mẫu prompt"
              description={getApiErrorMessage(error)}
            />
          ) : templates.length === 0 ? (
            <EmptyState
              icon={<Code2 size={20} />}
              title="Chưa có phiên bản prompt nào"
              description="Khi chưa có bản kích hoạt trong DB, hệ thống dùng platform_policy mặc định an toàn. Tạo phiên bản mới để tùy biến theo từng tác vụ."
              action={
                <Button size="sm" onClick={() => setDialogOpen(true)}>
                  <Plus size={16} />
                  Tạo phiên bản mới
                </Button>
              }
            />
          ) : (
            <div className="space-y-3">
              {templates.map((item) => {
                const activatingThis =
                  activateMutation.isPending &&
                  activateMutation.variables === item.id;
                return (
                  <div
                    key={item.id}
                    className="flex flex-wrap items-start justify-between gap-4 rounded-xl border border-border bg-surface p-4"
                  >
                    <div className="min-w-0 flex-1 space-y-2">
                      <div className="flex flex-wrap items-center gap-2">
                        <Badge variant="outline" className="font-mono">
                          {item.taskType}
                        </Badge>
                        <Badge variant="secondary" className="font-mono">
                          v{item.version}
                        </Badge>
                        <span className="font-semibold text-foreground">
                          {item.name}
                        </span>
                        <Badge variant={item.isActive ? "success" : "default"}>
                          {item.isActive ? "Đang kích hoạt" : "Bản nháp"}
                        </Badge>
                      </div>

                      <pre className="max-h-40 overflow-auto rounded-lg border border-border bg-muted/40 p-3 font-mono text-xs whitespace-pre-wrap text-foreground/90">
                        {item.templateBody}
                      </pre>

                      <p className="text-[11px] text-muted-foreground">
                        Tạo lúc:{" "}
                        {new Date(item.createdAt).toLocaleString("vi-VN")}
                      </p>
                    </div>

                    <div className="flex items-center">
                      {item.isActive ? (
                        <span className="inline-flex items-center gap-1.5 text-xs font-medium text-emerald-700 dark:text-emerald-400">
                          <CheckCircle2 size={15} />
                          Đang áp dụng
                        </span>
                      ) : (
                        <Button
                          size="sm"
                          variant="outline"
                          disabled={activateMutation.isPending}
                          onClick={() => {
                            activateMutation.mutate(item.id, {
                              onSuccess: (activated) => {
                                toast({
                                  title: `Đã kích hoạt ${activated.taskType} v${activated.version}`,
                                  description: activated.name,
                                  variant: "success",
                                });
                              },
                              onError: (err) => {
                                toast({
                                  title: "Không thể kích hoạt phiên bản",
                                  description: getApiErrorMessage(err),
                                  variant: "destructive",
                                });
                              },
                            });
                          }}
                        >
                          {activatingThis ? "Đang kích hoạt..." : "Kích hoạt"}
                        </Button>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </CardContent>
      </Card>

      <CreatePromptDialog
        key={`${taskFilter || "CHAT_MAIN"}-${String(dialogOpen)}`}
        open={dialogOpen}
        onOpenChange={setDialogOpen}
        defaultTaskType={taskFilter || "CHAT_MAIN"}
        isSubmitting={createMutation.isPending}
        onSubmit={(values) => {
          createMutation.mutate(values, {
            onSuccess: (created) => {
              setDialogOpen(false);
              toast({
                title: `Đã tạo ${created.taskType} v${created.version}`,
                description:
                  "Phiên bản đang ở trạng thái Bản nháp — bấm Kích hoạt để áp dụng.",
                variant: "success",
              });
            },
            onError: (err) => {
              toast({
                title: "Không thể tạo phiên bản prompt",
                description: getApiErrorMessage(err),
                variant: "destructive",
              });
            },
          });
        }}
      />
    </div>
  );
}
