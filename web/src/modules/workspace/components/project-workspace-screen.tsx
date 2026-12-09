"use client";

import { ExportButton } from "@/modules/export";
import { useDeletionSessions } from "../hooks/use-deletion-sessions";
import {
  DeletionSessionDialog,
  type DeletionTarget,
} from "./deletion-session-dialog";
import { ChaptersDialog } from "./chapters-dialog";
import { BranchActionDialog } from "./branch-action-dialog";
import type { SubBranchOutline } from "../api/branch.api";
import { useEffect, useState, type FormEvent } from "react";
import {
  MessageSquareText,
  PanelLeftClose,
  PanelLeftOpen,
  PanelRightOpen,
  Plus,
  Search,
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
import { useCurrentUser } from "@/modules/account";
import {
  CommandPaletteSearch,
  WorkspaceKnowledgePanel,
} from "@/modules/knowledge";
import { useProject } from "@/modules/project";
import { useWorkspaceUi } from "@/store/workspace-ui.store";
import type {
  ConversationView,
  ProjectWritableStatus,
  StageView,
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
import { WorkspaceRightRail } from "./workspace-right-rail";
import { WorkspaceSidebar } from "./workspace-sidebar";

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
  onSubmit: (values: { title: string; status: ProjectWritableStatus }) => void;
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

  const leftPanelOpen = useWorkspaceUi((state) => state.leftPanelOpen);
  const toggleLeftPanel = useWorkspaceUi((state) => state.toggleLeftPanel);
  const rightPanelOpen = useWorkspaceUi((state) => state.rightPanelOpen);
  const setRightPanelOpen = useWorkspaceUi((state) => state.setRightPanelOpen);
  const rightPanelTab = useWorkspaceUi((state) => state.rightPanelTab);
  const toggleRightPanelTab = useWorkspaceUi(
    (state) => state.toggleRightPanelTab,
  );
  const dualPaneSource = useWorkspaceUi((state) => state.dualPaneSource);
  const setCommandPaletteOpen = useWorkspaceUi(
    (state) => state.setCommandPaletteOpen,
  );
  const resetWorkspaceUi = useWorkspaceUi((state) => state.resetWorkspaceUi);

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
  const [deletionTarget, setDeletionTarget] = useState<DeletionTarget>();
  const deletionSessions = useDeletionSessions(userId, projectId);
  const [chaptersOpen, setChaptersOpen] = useState(false);
  const [branchStatuses, setBranchStatuses] = useState<
    Record<string, SubBranchOutline["status"]>
  >({});
  const [selectedBranchId, setSelectedBranchId] = useState<string>();
  const [selectedStageId, setSelectedStageId] = useState<string | null>(null);
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingConversation, setEditingConversation] =
    useState<ConversationView | null>(null);
  const [mobileLeftOpen, setMobileLeftOpen] = useState(false);
  const [createBranchStage, setCreateBranchStage] = useState<StageView | null>(
    null,
  );
  const [pendingQuotesByScope, setPendingQuotesByScope] = useState<
    Record<string, QuoteInput[]>
  >({});

  useEffect(() => {
    return () => {
      resetWorkspaceUi();
    };
  }, [projectId, resetWorkspaceUi]);

  useEffect(() => {
    const handleKeyDown = (event: KeyboardEvent) => {
      if (
        event.key !== "Escape" ||
        event.defaultPrevented ||
        document.querySelector('[role="dialog"]')
      )
        return;
      if (mobileLeftOpen) {
        setMobileLeftOpen(false);
      } else if (
        rightPanelOpen &&
        typeof window !== "undefined" &&
        window.matchMedia("(max-width: 1279px)").matches
      ) {
        setRightPanelOpen(false);
      }
    };
    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [mobileLeftOpen, rightPanelOpen, setRightPanelOpen]);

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
  const canManageChapters =
    activeStage?.status === "ACTIVE" &&
    activeConversation?.status === "ACTIVE" &&
    project?.status === "ACTIVE";

  const branchOutline = outline?.subBranches.find(
    (branch) =>
      branch.id === selectedBranchId && branch.mainStageId === activeStage?.id,
  );
  const activeBranch = branchOutline && {
    ...branchOutline,
    status: branchStatuses[branchOutline.id],
  };
  const { data: stageTurnsPage } = useStageTurns(
    user?.id,
    projectId,
    activeStage?.id,
    { limit: 50 },
  );
  const createBranchTurnsQuery = useStageTurns(
    user?.id,
    projectId,
    createBranchStage?.id,
    { limit: 50 },
  );
  const stageTurnOptions = (stageTurnsPage?.items ?? []).map((turn) => ({
    id: turn.id,
    sequenceNo: turn.sequenceNo,
  }));
  const mainScopeKey = `${activeConversation?.id ?? ""}:${activeStage?.id ?? ""}:main`;
  const activeScopeKey = `${activeConversation?.id ?? ""}:${activeStage?.id ?? ""}:${activeBranch?.id ?? "main"}`;
  const pendingQuotes = pendingQuotesByScope[activeScopeKey] ?? [];

  if (userLoading || projectLoading || conversationsLoading) {
    return (
      <div className="flex h-full min-h-0 w-full overflow-hidden bg-surface">
        <div className="hidden w-[272px] shrink-0 space-y-3 border-r border-border p-3 lg:block">
          <Skeleton className="h-24 w-full rounded-xl" />
          <Skeleton className="h-12 w-full rounded-xl" />
          <Skeleton className="h-12 w-full rounded-xl" />
        </div>
        <div className="flex min-w-0 flex-1 flex-col p-6">
          <Skeleton className="mx-auto h-10 w-full max-w-4xl rounded-xl" />
          <div className="mx-auto mt-6 w-full max-w-4xl flex-1 space-y-4">
            <Skeleton className="ml-auto h-20 w-2/3 rounded-2xl" />
            <Skeleton className="h-32 w-full rounded-2xl" />
          </div>
          <Skeleton className="mx-auto h-24 w-full max-w-4xl rounded-2xl" />
        </div>
        <div className="hidden w-[54px] shrink-0 border-l border-border bg-background/80 sm:block" />
      </div>
    );
  }

  if (projectError || conversationsError) {
    return (
      <div className="mx-auto max-w-4xl px-6 py-8">
        <AlertBanner
          variant="destructive"
          title="Không thể mở không gian dự án"
          description={getApiErrorMessage(projectError ?? conversationsError)}
        />
      </div>
    );
  }

  const openNewConversationDialog = () => {
    setEditingConversation(null);
    setDialogOpen(true);
    setMobileLeftOpen(false);
  };

  const openEditConversationDialog = (conv: ConversationView) => {
    setEditingConversation(conv);
    setDialogOpen(true);
    setMobileLeftOpen(false);
  };

  const handleSelectConversation = (conv: ConversationView) => {
    setChaptersOpen(false);
    setCreateBranchStage(null);
    setSelectedBranchId(undefined);
    setSelectedConversationId(conv.id);
    setSelectedStageId(conv.mainStageId);
    setMobileLeftOpen(false);
  };

  const handleSelectStage = (stageId: string) => {
    setChaptersOpen(false);
    setSelectedBranchId(undefined);
    setSelectedStageId(stageId);
    setMobileLeftOpen(false);
  };

  const handleSelectBranch = (branch?: SubBranchOutline) => {
    if (branch) {
      setSelectedStageId(branch.mainStageId);
      if (branch.status)
        setBranchStatuses((statuses) => ({
          ...statuses,
          [branch.id]: branch.status,
        }));
    }
    setSelectedBranchId(branch?.id);
    setMobileLeftOpen(false);
  };

  const openDeletion = (target: DeletionTarget) => {
    const existing = deletionSessions.sessions.find(
      (ref) =>
        ref.conversationId === target.conversationId &&
        ref.stageId === target.stageId,
    );
    setMobileLeftOpen(false);
    setDeletionTarget({
      ...target,
      sessionId: target.sessionId ?? existing?.sessionId,
    });
  };

  const renderSidebar = (isMobile: boolean) => (
    <WorkspaceSidebar
      projectId={projectId}
      project={project}
      conversations={conversations}
      activeConversation={activeConversation}
      outline={outline}
      outlineLoading={outlineLoading}
      outlineError={outlineError}
      activeStage={activeStage}
      onSelectConversation={handleSelectConversation}
      onSelectStage={handleSelectStage}
      activeBranch={activeBranch}
      onSelectBranch={handleSelectBranch}
      onCreateBranch={
        activeConversation?.status === "ACTIVE" && project?.status === "ACTIVE"
          ? (stage) => {
              setMobileLeftOpen(false);
              setCreateBranchStage(stage);
            }
          : undefined
      }
      onManageChapters={
        canManageChapters
          ? () => {
              setMobileLeftOpen(false);
              setChaptersOpen(true);
            }
          : undefined
      }
      onNewConversation={openNewConversationDialog}
      onEditConversation={openEditConversationDialog}
      onDeleteConversation={
        project?.status !== "DELETING"
          ? (conversation) =>
              openDeletion({
                conversationId: conversation.id,
                title: conversation.title,
              })
          : undefined
      }
      onDeleteStage={
        activeConversation && project?.status !== "DELETING"
          ? (stage) =>
              openDeletion({
                conversationId: activeConversation.id,
                stageId: stage.id,
                title: stage.title,
              })
          : undefined
      }
      deletionSessions={
        deletionSessions.sessions.length > 0 && (
          <section
            aria-label="Phiên xóa đang theo dõi"
            className="space-y-1 rounded-lg border border-border p-2"
          >
            <h2 className="text-sm font-medium">Phiên xóa đang theo dõi</h2>
            {deletionSessions.sessions.map((ref) => (
              <Button
                key={ref.sessionId}
                size="sm"
                variant="outline"
                className="w-full"
                onClick={() => openDeletion(ref)}
              >
                {ref.stageId
                  ? "Tiếp tục xóa Main Stage"
                  : "Tiếp tục xóa hội thoại"}
              </Button>
            ))}
          </section>
        )
      }
      onCloseMobile={isMobile ? () => setMobileLeftOpen(false) : undefined}
    />
  );

  const renderInspector = () => (
    <WorkspaceKnowledgePanel
      userId={userId}
      projectId={projectId}
      conversationId={activeConversation?.id}
      stageTurns={stageTurnOptions}
      onSelectStage={(convId, stageId) => {
        if (convId) {
          setSelectedConversationId(convId);
        }
        handleSelectStage(stageId);
      }}
      isInSubBranch={Boolean(activeBranch)}
      onAttachQuote={(quote, target = "current") => {
        if (!activeConversation || !activeStage) return;
        const targetScopeKey = target === "main" ? mainScopeKey : activeScopeKey;
        setPendingQuotesByScope((prev) => ({
          ...prev,
          [targetScopeKey]: [...(prev[targetScopeKey] ?? []), quote],
        }));
        if (target === "main" && activeBranch) {
          setSelectedBranchId(undefined);
        }
      }}
      onClose={() => setRightPanelOpen(false)}
    />
  );

  return (
    <div className="relative flex h-full min-h-0 w-full overflow-hidden bg-surface">
      {leftPanelOpen ? (
        <aside
          aria-label="Thanh hội thoại và Outline"
          className="hidden lg:flex lg:w-[272px] lg:shrink-0 lg:flex-col border-r border-border bg-surface"
        >
          {renderSidebar(false)}
        </aside>
      ) : null}

      {mobileLeftOpen ? (
        <div className="fixed inset-0 z-40 flex lg:hidden">
          <div
            aria-hidden="true"
            className="fixed inset-0 bg-slate-900/40"
            onClick={() => setMobileLeftOpen(false)}
          />
          <aside
            aria-label="Thanh hội thoại và Outline"
            className="relative z-10 flex h-full w-[288px] max-w-[85vw] flex-col border-r border-border bg-surface shadow-xl"
          >
            {renderSidebar(true)}
          </aside>
        </div>
      ) : null}

      <section className="flex min-h-0 min-w-0 flex-1 flex-col bg-surface">
        <header className="flex h-12 shrink-0 items-center justify-between gap-2 border-b border-border bg-surface/95 px-3 sm:px-4">
          <div className="flex min-w-0 items-center gap-2">
            <Button
              type="button"
              variant="ghost"
              size="icon"
              aria-expanded={leftPanelOpen}
              aria-label={
                leftPanelOpen ? "Thu gọn thanh hội thoại" : "Mở thanh hội thoại"
              }
              title={
                leftPanelOpen ? "Thu gọn thanh hội thoại" : "Mở thanh hội thoại"
              }
              onClick={toggleLeftPanel}
              className="hidden h-8 w-8 shrink-0 lg:inline-flex"
            >
              {leftPanelOpen ? (
                <PanelLeftClose size={17} />
              ) : (
                <PanelLeftOpen size={17} />
              )}
            </Button>

            <Button
              type="button"
              variant="ghost"
              size="icon"
              aria-expanded={mobileLeftOpen}
              aria-label="Mở thanh hội thoại"
              onClick={() => setMobileLeftOpen(true)}
              className="h-8 w-8 shrink-0 lg:hidden"
            >
              <PanelLeftOpen size={17} />
            </Button>

            {!leftPanelOpen ? (
              <Button
                type="button"
                variant="outline"
                size="icon"
                aria-label="Hội thoại mới"
                title="Hội thoại mới"
                onClick={openNewConversationDialog}
                className="hidden h-8 w-8 shrink-0 lg:inline-flex"
              >
                <Plus size={15} />
              </Button>
            ) : null}

            <span className="truncate text-sm font-semibold text-foreground">
              {activeConversation
                ? activeConversation.title
                : (project?.name ?? "Main Stage")}
            </span>

            {stages.length > 1 && activeStage ? (
              <Select
                aria-label="Chọn Main Stage"
                value={activeStage.id}
                onChange={(event) => handleSelectStage(event.target.value)}
                className="h-7 w-auto max-w-44 rounded-lg px-2 py-0 text-xs font-medium"
              >
                {stages.map((stage) => (
                  <option key={stage.id} value={stage.id}>
                    #{stage.stageOrder} · {stage.title}
                  </option>
                ))}
              </Select>
            ) : activeStage ? (
              <Badge
                variant={
                  activeStage.status === "ACTIVE" ? "success" : "secondary"
                }
                className="shrink-0 font-mono text-[10px]"
              >
                Stage #{activeStage.stageOrder} · {activeStage.status}
              </Badge>
            ) : null}
          </div>

          <div className="flex shrink-0 items-center gap-1.5">
            {project && project.status !== "DELETING" && (
              <ExportButton
                key={`${projectId}:${activeConversation?.id ?? ""}`}
                userId={userId}
                compact
                targets={[
                  { exportScope: "PROJECT_ARCHIVE", projectId },
                  { exportScope: "PROJECT_CONFIGURATION", projectId },
                  ...(activeConversation
                    ? [
                        {
                          exportScope: "CONVERSATION" as const,
                          projectId,
                          conversationId: activeConversation.id,
                        },
                      ]
                    : []),
                ]}
              />
            )}
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => setCommandPaletteOpen(true)}
              className="hidden h-8 gap-2 rounded-lg border-border/80 bg-background/60 px-2.5 text-xs font-medium text-muted-foreground hover:text-foreground md:inline-flex"
            >
              <Search size={13} aria-hidden="true" />
              <span>Tìm kiếm</span>
              <kbd className="rounded border border-border bg-surface px-1 font-mono text-[10px]">
                Ctrl+K
              </kbd>
            </Button>

            <Button
              type="button"
              variant={rightPanelOpen ? "secondary" : "ghost"}
              size="icon"
              aria-label="Mở bảng tri thức"
              aria-expanded={rightPanelOpen}
              onClick={() => toggleRightPanelTab(rightPanelTab)}
              className="h-8 w-8 sm:hidden"
            >
              <PanelRightOpen size={17} />
            </Button>
          </div>
        </header>

        <div className="min-h-0 flex-1">
          {activeConversation && activeStage ? (
            <StageChatPanel
              key={activeScopeKey}
              userId={userId}
              projectId={projectId}
              conversationId={activeConversation.id}
              stageId={activeStage.id}
              stageStatus={activeStage.status}
              projectStatus={project?.status ?? "LOCKED_READONLY"}
              conversationStatus={activeConversation.status}
              branch={activeBranch}
              onSelectBranch={handleSelectBranch}
              onSelectStage={handleSelectStage}
              pendingQuotes={pendingQuotes}
              onRemovePendingQuote={(quoteRefId) =>
                setPendingQuotesByScope((prev) => ({
                  ...prev,
                  [activeScopeKey]: (prev[activeScopeKey] ?? []).filter(
                    (q) => q.quoteRefId !== quoteRefId,
                  ),
                }))
              }
              onClearPendingQuotes={() =>
                setPendingQuotesByScope((prev) => ({
                  ...prev,
                  [activeScopeKey]: [],
                }))
              }
            />
          ) : (
            <div className="flex h-full items-center justify-center p-6">
              <EmptyState
                icon={<MessageSquareText size={24} />}
                title="Chưa chọn hội thoại"
                description="Tạo hoặc chọn một hội thoại ở thanh bên trái để bắt đầu trao đổi với ContextFlow AI."
                action={
                  <Button type="button" onClick={openNewConversationDialog}>
                    <Plus size={15} aria-hidden="true" />
                    Tạo hội thoại mới
                  </Button>
                }
              />
            </div>
          )}
        </div>
      </section>

      {rightPanelOpen ? (
        <>
          <aside
            aria-label="Bảng tri thức và điều hướng"
            className="hidden xl:flex xl:w-[410px] 2xl:w-[440px] xl:shrink-0 xl:flex-col border-l border-border bg-surface"
          >
            {renderInspector()}
          </aside>

          <div className="fixed inset-0 z-40 flex justify-end xl:hidden">
            <div
              aria-hidden="true"
              className="fixed inset-0 bg-slate-900/40"
              onClick={() => setRightPanelOpen(false)}
            />
            <aside
              aria-label="Bảng tri thức và điều hướng"
              className="relative z-10 flex h-full w-[420px] max-w-[92vw] flex-col border-l border-border bg-surface shadow-xl"
            >
              {renderInspector()}
            </aside>
          </div>
        </>
      ) : null}

      <WorkspaceRightRail
        activeTab={rightPanelTab}
        isOpen={rightPanelOpen}
        hasDualPaneSource={Boolean(dualPaneSource)}
        onToggleTab={toggleRightPanelTab}
      />

      {chaptersOpen && canManageChapters && (
        <ChaptersDialog
          key={activeStage.id}
          userId={userId}
          projectId={projectId}
          conversationId={activeConversation.id}
          stageId={activeStage.id}
          onClose={() => setChaptersOpen(false)}
        />
      )}
      {createBranchStage && activeConversation && (
        <BranchActionDialog
          key={`create-branch-${createBranchStage.id}`}
          action={{ kind: "create" }}
          userId={userId}
          projectId={projectId}
          conversationId={activeConversation.id}
          stageId={createBranchStage.id}
          turns={createBranchTurnsQuery.data?.items ?? []}
          turnsLoading={createBranchTurnsQuery.isLoading}
          onClose={() => setCreateBranchStage(null)}
          onSelectBranch={handleSelectBranch}
          onSelectStage={handleSelectStage}
        />
      )}
      {deletionTarget && (
        <DeletionSessionDialog
          userId={userId}
          projectId={projectId}
          target={deletionTarget}
          onClose={() => setDeletionTarget(undefined)}
          onStarted={deletionSessions.remember}
          onFinished={(sessionId) => {
            deletionSessions.forget(sessionId);
            setDeletionTarget(undefined);
          }}
        />
      )}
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
