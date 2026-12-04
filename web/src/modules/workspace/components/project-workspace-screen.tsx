"use client";

import Link from "next/link";
import { useState, type FormEvent } from "react";
import {
  ArrowLeft,
  BookOpen,
  GitBranch,
  Layers,
  MessageSquareText,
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
} from "@/components/ui";
import { getApiErrorMessage } from "@/lib/api/client";
import { ROUTES } from "@/lib/routes";
import { cn } from "@/lib/utils";
import { useCurrentUser } from "@/modules/account";
import {
  CommandPaletteSearch,
  WorkspaceKnowledgePanel,
} from "@/modules/knowledge";
import { useProject } from "@/modules/project";
import type {
  ConversationView,
  ProjectWritableStatus,
} from "../api/conversation.api";
import type { QuoteInput } from "../api/chat.api";
import {
  useConversationOutline,
  useConversations,
  useCreateConversation,
  usePatchConversation,
} from "../hooks/use-conversations";
import { useStageTurns } from "../hooks/use-stage-turns";
import { StageChatPanel } from "./stage-chat-panel";

export interface ProjectWorkspaceScreenProps {
  projectId: string;
}

function ConversationFormDialog({
  open,
  onOpenChange,
  editingConversation,
  isSubmitting,
  onSubmit,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  editingConversation: ConversationView | null;
  isSubmitting: boolean;
  onSubmit: (values: {
    title: string;
    status: ProjectWritableStatus;
  }) => void;
}) {
  const [title, setTitle] = useState(editingConversation?.title ?? "");
  const [status, setStatus] = useState<ProjectWritableStatus>(
    editingConversation?.status === "ARCHIVED" ? "ARCHIVED" : "ACTIVE",
  );

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    const trimmed = title.trim();
    if (!trimmed) return;
    onSubmit({ title: trimmed, status });
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogHeader>
        <DialogTitle>
          {editingConversation ? "Cập nhật hội thoại" : "Tạo hội thoại mới"}
        </DialogTitle>
        <DialogDescription>
          Mỗi hội thoại được khởi tạo sẵn Main Stage đầu tiên để bắt đầu trao
          đổi với AI.
        </DialogDescription>
      </DialogHeader>
      <form onSubmit={handleSubmit}>
        <DialogBody className="space-y-4">
          <label className="block space-y-1.5 text-sm">
            <span className="font-medium">Tiêu đề hội thoại</span>
            <Input
              value={title}
              onChange={(event) => setTitle(event.target.value)}
              placeholder="Ví dụ: Thiết kế luồng Chat SSE"
              required
            />
          </label>
          {editingConversation ? (
            <label className="block space-y-1.5 text-sm">
              <span className="font-medium">Trạng thái</span>
              <Select
                value={status}
                onChange={(event) =>
                  setStatus(event.target.value as ProjectWritableStatus)
                }
              >
                <option value="ACTIVE">ACTIVE (Đang mở)</option>
                <option value="ARCHIVED">ARCHIVED (Lưu trữ)</option>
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
              : editingConversation
                ? "Cập nhật"
                : "Tạo hội thoại"}
          </Button>
        </DialogFooter>
      </form>
    </Dialog>
  );
}

export function ProjectWorkspaceScreen({
  projectId,
}: ProjectWorkspaceScreenProps) {
  const { toast } = useToast();
  const { data: user, isLoading: userLoading } = useCurrentUser();
  const userId = user?.id ?? "";

  const {
    data: project,
    isLoading: projectLoading,
    error: projectError,
  } = useProject(user?.id, projectId);
  const {
    data: conversationsPage,
    isLoading: conversationsLoading,
    error: conversationsError,
  } = useConversations(user?.id, projectId, { page: 0, size: 50 });

  const createConversation = useCreateConversation(userId, projectId);
  const patchConversation = usePatchConversation(userId, projectId);

  const [selectedConversationId, setSelectedConversationId] = useState<
    string | null
  >(null);
  const [selectedStageId, setSelectedStageId] = useState<string | null>(null);
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingConversation, setEditingConversation] =
    useState<ConversationView | null>(null);
  const [pendingQuotesState, setPendingQuotesState] = useState<{
    scopeKey: string;
    items: QuoteInput[];
  }>({ scopeKey: "", items: [] });

  const conversations = conversationsPage?.items ?? [];
  const activeConversation =
    conversations.find((c) => c.id === selectedConversationId) ??
    conversations[0] ??
    null;

  const {
    data: outline,
    isLoading: outlineLoading,
    error: outlineError,
  } = useConversationOutline(user?.id, projectId, activeConversation?.id);

  const stages = outline?.stages ?? [];
  const activeStage =
    stages.find((s) => s.id === selectedStageId) ??
    stages.find((s) => s.id === activeConversation?.mainStageId) ??
    stages[0] ??
    null;

  const { data: stageTurnsPage } = useStageTurns(
    user?.id,
    projectId,
    activeStage?.id,
    { limit: 50 },
  );
  const stageTurnOptions = (stageTurnsPage?.items ?? []).map((turn) => ({
    id: turn.id,
    sequenceNo: turn.sequenceNo,
  }));
  const activeScopeKey = `${activeConversation?.id ?? ""}:${activeStage?.id ?? ""}`;
  const pendingQuotes =
    pendingQuotesState.scopeKey === activeScopeKey
      ? pendingQuotesState.items
      : [];

  if (userLoading || projectLoading || conversationsLoading) {
    return (
      <div className="mx-auto max-w-7xl space-y-4 px-6 py-8">
        <Skeleton className="h-12 w-72" />
        <div className="grid gap-6 lg:grid-cols-12">
          <Skeleton className="h-96 rounded-2xl lg:col-span-4" />
          <Skeleton className="h-96 rounded-2xl lg:col-span-8" />
        </div>
      </div>
    );
  }

  if (projectError || conversationsError) {
    return (
      <div className="mx-auto max-w-5xl px-6 py-8">
        <AlertBanner
          variant="destructive"
          title="Không thể mở không gian dự án"
          description={getApiErrorMessage(projectError ?? conversationsError)}
        />
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-[1440px] space-y-6 px-6 py-6">
      <div className="flex flex-wrap items-center justify-between gap-4 border-b border-border pb-4">
        <div className="space-y-1">
          <div className="flex items-center gap-2">
            <Link
              href={ROUTES.projects}
              className={buttonVariants({ variant: "ghost", size: "sm" })}
            >
              <ArrowLeft size={16} />
              Dự án
            </Link>
            {project ? (
              <Badge
                variant={project.status === "ACTIVE" ? "success" : "secondary"}
              >
                {project.status}
              </Badge>
            ) : null}
          </div>
          <h1 className="text-2xl font-semibold">
            {project?.name ?? "Không gian dự án"}
          </h1>
          {project?.description ? (
            <p className="text-sm text-muted-foreground">
              {project.description}
            </p>
          ) : null}
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Link
            href={ROUTES.projectIntelligence(projectId)}
            className={buttonVariants({ variant: "outline", size: "sm" })}
          >
            <SlidersHorizontal size={16} />
            Project Intelligence
          </Link>
          <Button
            size="sm"
            onClick={() => {
              setEditingConversation(null);
              setDialogOpen(true);
            }}
          >
            <Plus size={16} />
            Hội thoại mới
          </Button>
        </div>
      </div>

      <div className="grid gap-6 xl:grid-cols-12">
        <div className="space-y-4 xl:col-span-3">
          <Card>
            <CardHeader className="pb-3">
              <div className="flex items-center justify-between">
                <CardTitle>Hội thoại ({conversations.length})</CardTitle>
              </div>
              <CardDescription>
                Chọn một hội thoại để xem Outline và Main Stage.
              </CardDescription>
            </CardHeader>
            <CardContent className="space-y-2">
              {conversations.length === 0 ? (
                <EmptyState
                  icon={<MessageSquareText size={20} />}
                  title="Chưa có hội thoại"
                  description="Tạo hội thoại đầu tiên để khởi tạo Main 1."
                  action={
                    <Button
                      size="sm"
                      onClick={() => {
                        setEditingConversation(null);
                        setDialogOpen(true);
                      }}
                    >
                      <Plus size={15} />
                      Tạo hội thoại
                    </Button>
                  }
                />
              ) : (
                conversations.map((conv) => {
                  const isSelected = activeConversation?.id === conv.id;
                  return (
                    <div
                      key={conv.id}
                      className={cn(
                        "flex items-center justify-between gap-2 rounded-xl border p-3 transition-colors",
                        isSelected
                          ? "border-primary bg-primary/5"
                          : "border-border hover:bg-muted/50",
                      )}
                    >
                      <button
                        type="button"
                        onClick={() => {
                          setSelectedConversationId(conv.id);
                          setSelectedStageId(conv.mainStageId);
                        }}
                        className="min-w-0 flex-1 cursor-pointer text-left"
                      >
                        <div className="truncate text-sm font-semibold">
                          {conv.title}
                        </div>
                        <div className="mt-1 flex items-center gap-2 text-xs text-muted-foreground">
                          <Badge
                            variant={
                              conv.status === "ACTIVE" ? "success" : "secondary"
                            }
                          >
                            {conv.status}
                          </Badge>
                          <span>
                            {new Date(conv.updatedAt).toLocaleDateString(
                              "vi-VN",
                            )}
                          </span>
                        </div>
                      </button>

                      <Button
                        variant="ghost"
                        size="icon"
                        aria-label={`Sửa ${conv.title}`}
                        onClick={() => {
                          setEditingConversation(conv);
                          setDialogOpen(true);
                        }}
                      >
                        <Pencil size={14} />
                      </Button>
                    </div>
                  );
                })
              )}
            </CardContent>
          </Card>

          {activeConversation ? (
            <Card>
              <CardHeader className="pb-3">
                <CardTitle>Conversation Outline</CardTitle>
                <CardDescription>
                  Cấu trúc Main Stages, Chapters và Sub-Branches.
                </CardDescription>
              </CardHeader>
              <CardContent className="space-y-4">
                {outlineLoading ? (
                  <Skeleton className="h-28 w-full rounded-xl" />
                ) : outlineError ? (
                  <AlertBanner
                    variant="destructive"
                    description={getApiErrorMessage(outlineError)}
                  />
                ) : outline ? (
                  <>
                    <div className="space-y-2">
                      <div className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-muted-foreground">
                        <Layers size={14} />
                        Main Stages ({outline.stages.length})
                      </div>
                      <div className="space-y-1.5">
                        {outline.stages.map((stage) => {
                          const isStageSelected = activeStage?.id === stage.id;
                          return (
                            <button
                              key={stage.id}
                              type="button"
                              onClick={() => setSelectedStageId(stage.id)}
                              className={cn(
                                "flex w-full cursor-pointer items-center justify-between rounded-lg border px-3 py-2 text-left text-sm transition-colors",
                                isStageSelected
                                  ? "border-primary bg-primary/5 font-medium"
                                  : "border-border hover:bg-muted/50",
                              )}
                            >
                              <span className="truncate">
                                #{stage.stageOrder} · {stage.title}
                              </span>
                              <Badge
                                variant={
                                  stage.status === "ACTIVE"
                                    ? "success"
                                    : "secondary"
                                }
                              >
                                {stage.status}
                              </Badge>
                            </button>
                          );
                        })}
                      </div>
                    </div>

                    <div className="space-y-1.5 border-t border-border pt-3">
                      <div className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-muted-foreground">
                        <BookOpen size={14} />
                        Chapters ({outline.chapters.length})
                      </div>
                      {outline.chapters.length === 0 ? (
                        <p className="text-xs text-muted-foreground">
                          Chưa có chapter (sẽ có ở Mốc 2).
                        </p>
                      ) : (
                        <ul className="space-y-1 text-xs">
                          {outline.chapters.map((ch) => (
                            <li key={ch.id} className="truncate">
                              {ch.displayOrder}. {ch.title}
                            </li>
                          ))}
                        </ul>
                      )}
                    </div>

                    <div className="space-y-1.5 border-t border-border pt-3">
                      <div className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-muted-foreground">
                        <GitBranch size={14} />
                        Sub-Branches ({outline.subBranches.length})
                      </div>
                      {outline.subBranches.length === 0 ? (
                        <p className="text-xs text-muted-foreground">
                          Chưa có nhánh phụ (sẽ có ở Mốc 2).
                        </p>
                      ) : (
                        <ul className="space-y-1 text-xs">
                          {outline.subBranches.map((sb) => (
                            <li key={sb.id} className="truncate">
                              {sb.title}
                            </li>
                          ))}
                        </ul>
                      )}
                    </div>
                  </>
                ) : null}
              </CardContent>
            </Card>
          ) : null}
        </div>

        <div className="xl:col-span-5">
          <Card className="h-full">
            <CardHeader>
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <CardTitle>
                    {activeConversation
                      ? activeConversation.title
                      : "Main Stage"}
                  </CardTitle>
                  <CardDescription>
                    {activeStage
                      ? `Stage #${activeStage.stageOrder}: ${activeStage.title} (${activeStage.status})`
                      : "Chọn hoặc tạo hội thoại để bắt đầu."}
                  </CardDescription>
                </div>
                {activeStage ? (
                  <Badge variant="outline" className="font-mono text-xs">
                    {activeStage.id}
                  </Badge>
                ) : null}
              </div>
            </CardHeader>
            <CardContent>
              {activeConversation && activeStage ? (
                <StageChatPanel
                  key={`${activeConversation.id}-${activeStage.id}`}
                  userId={userId}
                  projectId={projectId}
                  conversationId={activeConversation.id}
                  stageId={activeStage.id}
                  stageStatus={activeStage.status}
                  pendingQuotes={pendingQuotes}
                  onRemovePendingQuote={(quoteRefId) =>
                    setPendingQuotesState((prev) => ({
                      scopeKey: activeScopeKey,
                      items:
                        prev.scopeKey === activeScopeKey
                          ? prev.items.filter((q) => q.quoteRefId !== quoteRefId)
                          : [],
                    }))
                  }
                  onClearPendingQuotes={() =>
                    setPendingQuotesState({ scopeKey: activeScopeKey, items: [] })
                  }
                />
              ) : (
                <EmptyState
                  icon={<MessageSquareText size={22} />}
                  title="Chưa chọn hội thoại"
                  description="Tạo hoặc chọn một hội thoại ở cột bên trái."
                />
              )}
            </CardContent>
          </Card>
        </div>

        <div className="xl:col-span-4">
          <WorkspaceKnowledgePanel
            userId={userId}
            projectId={projectId}
            conversationId={activeConversation?.id}
            stageTurns={stageTurnOptions}
            onSelectStage={(convId, stageId) => {
              if (convId) {
                setSelectedConversationId(convId);
              }
              setSelectedStageId(stageId);
            }}
            onAttachQuote={(quote) => {
              if (!activeConversation || !activeStage) return;
              setPendingQuotesState((prev) => {
                const current =
                  prev.scopeKey === activeScopeKey ? prev.items : [];
                return {
                  scopeKey: activeScopeKey,
                  items: [...current, quote],
                };
              });
            }}
          />
        </div>
      </div>

      <ConversationFormDialog
        key={`${editingConversation?.id ?? "new-conv"}-${String(dialogOpen)}`}
        open={dialogOpen}
        onOpenChange={setDialogOpen}
        editingConversation={editingConversation}
        isSubmitting={
          createConversation.isPending || patchConversation.isPending
        }
        onSubmit={(values) => {
          if (editingConversation) {
            patchConversation.mutate(
              {
                conversationId: editingConversation.id,
                input: { title: values.title, status: values.status },
              },
              {
                onSuccess: () => {
                  setDialogOpen(false);
                  toast({
                    title: "Đã cập nhật hội thoại",
                    variant: "success",
                  });
                },
                onError: (error) => {
                  toast({
                    title: "Không thể cập nhật hội thoại",
                    description: getApiErrorMessage(error),
                    variant: "destructive",
                  });
                },
              },
            );
          } else {
            createConversation.mutate(
              { title: values.title },
              {
                onSuccess: (created) => {
                  setSelectedConversationId(created.id);
                  setSelectedStageId(created.mainStageId);
                  setDialogOpen(false);
                  toast({ title: "Đã tạo hội thoại mới", variant: "success" });
                },
                onError: (error) => {
                  toast({
                    title: "Không thể tạo hội thoại",
                    description: getApiErrorMessage(error),
                    variant: "destructive",
                  });
                },
              },
            );
          }
        }}
      />
      <CommandPaletteSearch
        userId={userId}
        projectId={projectId}
        onNavigateConversation={(convId, stageId) => {
          setSelectedConversationId(convId);
          setSelectedStageId(stageId);
        }}
      />
    </div>
  );
}
