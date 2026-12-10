"use client";

import Link from "next/link";
import { useState, type ReactNode } from "react";
import {
  ArrowLeft,
  BookOpen,
  ChevronDown,
  ChevronRight,
  GitBranch,
  Layers,
  MessageSquareText,
  Pencil,
  Plus,
  SlidersHorizontal,
  Trash2,
  X,
} from "lucide-react";
import { AlertBanner, EmptyState, Skeleton } from "@/components/feedback";
import { Badge, Button, buttonVariants } from "@/components/ui";
import { getApiErrorMessage } from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";
import { ROUTES } from "@/lib/routes";
import { cn } from "@/lib/utils";
import type {
  ConversationOutlineView,
  ConversationView,
  StageView,
} from "../api/conversation.api";

import type { SubBranchOutline } from "../api/branch.api";

type ProjectView = components["schemas"]["ProjectView"];

export interface WorkspaceSidebarProps {
  projectId: string;
  project?: ProjectView;
  conversations: ConversationView[];
  activeConversation: ConversationView | null;
  outline?: ConversationOutlineView;
  outlineLoading: boolean;
  outlineError: unknown;
  activeStage: StageView | null;
  onSelectConversation: (conversation: ConversationView) => void;
  activeBranch?: SubBranchOutline;
  onManageChapters?: () => void;
  onSelectBranch: (branch: SubBranchOutline) => void;
  onCreateBranch?: (stage: StageView) => void;
  onSelectStage: (stageId: string) => void;
  onNewConversation: () => void;
  deletionSessions?: ReactNode;
  onDeleteConversation?: (conversation: ConversationView) => void;
  onDeleteStage?: (stage: StageView) => void;
  onEditConversation: (conversation: ConversationView) => void;
  onCloseMobile?: () => void;
}

export function WorkspaceSidebar({
  projectId,
  project,
  conversations,
  activeConversation,
  outline,
  outlineLoading,
  outlineError,
  activeStage,
  onSelectConversation,
  activeBranch,
  onSelectBranch,
  onCreateBranch,
  onManageChapters,
  onSelectStage,
  onNewConversation,
  deletionSessions,
  onDeleteConversation,
  onDeleteStage,
  onEditConversation,
  onCloseMobile,
}: WorkspaceSidebarProps) {
  const [outlineOpen, setOutlineOpen] = useState(true);

  return (
    <div className="flex h-full min-h-0 flex-col bg-surface">
      <div className="shrink-0 space-y-2.5 border-b border-border p-3">
        <div className="flex items-center justify-between gap-2">
          <div className="flex min-w-0 items-center gap-1.5">
            <Link
              href={ROUTES.projects}
              className={cn(
                buttonVariants({ variant: "ghost", size: "sm" }),
                "h-7 px-2 text-xs text-muted-foreground hover:text-foreground",
              )}
            >
              <ArrowLeft size={14} aria-hidden="true" />
              Dự án
            </Link>
            {project ? (
              <Badge
                variant={project.status === "ACTIVE" ? "success" : "secondary"}
                className="text-[10px]"
              >
                {project.status}
              </Badge>
            ) : null}
          </div>

          {onCloseMobile ? (
            <Button
              type="button"
              variant="ghost"
              size="icon"
              aria-label="Đóng thanh hội thoại"
              onClick={onCloseMobile}
              className="h-8 w-8 shrink-0 lg:hidden"
            >
              <X size={16} />
            </Button>
          ) : null}
        </div>

        <div className="min-w-0 px-0.5">
          <h1 className="truncate text-sm font-semibold text-foreground">
            {project?.name ?? "Không gian dự án"}
          </h1>
          {project?.description ? (
            <p className="mt-0.5 line-clamp-2 text-xs leading-relaxed text-muted-foreground">
              {project.description}
            </p>
          ) : null}
        </div>

        <Button
          type="button"
          variant="outline"
          size="sm"
          onClick={onNewConversation}
          className="w-full justify-start border-border/80 bg-background/50 font-medium hover:bg-muted"
        >
          <Plus size={15} aria-hidden="true" />
          Hội thoại mới
        </Button>
      </div>

      <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-2.5">
        {deletionSessions}
        <section aria-label="Danh sách hội thoại" className="space-y-1.5">
          <div className="flex items-center justify-between px-1.5">
            <span className="text-[11px] font-semibold uppercase tracking-wider text-muted-foreground">
              Hội thoại ({conversations.length})
            </span>
          </div>

          {conversations.length === 0 ? (
            <EmptyState
              icon={<MessageSquareText size={18} />}
              title="Chưa có hội thoại"
              description="Tạo hội thoại đầu tiên để khởi tạo Main 1."
              action={
                <Button type="button" size="sm" onClick={onNewConversation}>
                  <Plus size={14} aria-hidden="true" />
                  Tạo hội thoại
                </Button>
              }
            />
          ) : (
            <div className="space-y-1">
              {conversations.map((conv) => {
                const isSelected = activeConversation?.id === conv.id;
                return (
                  <div
                    key={conv.id}
                    className={cn(
                      "group flex items-center gap-1 rounded-xl px-2.5 py-2 transition-colors",
                      isSelected
                        ? "bg-primary/10 text-primary"
                        : "text-foreground hover:bg-muted/70",
                    )}
                  >
                    <button
                      type="button"
                      onClick={() => onSelectConversation(conv)}
                      className="min-w-0 flex-1 cursor-pointer text-left"
                    >
                      <div className="truncate text-sm font-medium">
                        {conv.title}
                      </div>
                      <div className="mt-0.5 flex items-center gap-1.5 text-[11px] text-muted-foreground">
                        <span
                          aria-hidden="true"
                          className={cn(
                            "h-1.5 w-1.5 shrink-0 rounded-full",
                            conv.status === "ACTIVE"
                              ? "bg-emerald-500"
                              : "bg-slate-400",
                          )}
                        />
                        <span>{conv.status}</span>
                        <span aria-hidden="true">·</span>
                        <span>
                          {new Date(conv.updatedAt).toLocaleDateString("vi-VN")}
                        </span>
                      </div>
                    </button>

                    <Button
                      type="button"
                      variant="ghost"
                      size="icon"
                      aria-label={`Sửa ${conv.title}`}
                      onClick={() => onEditConversation(conv)}
                      className="h-7 w-7 shrink-0 text-muted-foreground opacity-80 transition-opacity hover:text-foreground group-hover:opacity-100 focus-visible:opacity-100"
                    >
                      <Pencil size={13} />
                    </Button>
                    {onDeleteConversation && conv.status !== "DELETING" && (
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon"
                        aria-label={`Xóa hội thoại ${conv.title}`}
                        onClick={() => onDeleteConversation(conv)}
                        className="shrink-0"
                      >
                        <Trash2 size={14} aria-hidden="true" />
                      </Button>
                    )}
                  </div>
                );
              })}
            </div>
          )}
        </section>

        {activeConversation ? (
          <section
            aria-label="Conversation Outline"
            className="space-y-2 border-t border-border pt-3"
          >
            <button
              type="button"
              aria-expanded={outlineOpen}
              onClick={() => setOutlineOpen((prev) => !prev)}
              className="flex w-full cursor-pointer items-center justify-between rounded-lg px-1.5 py-1 text-left text-[11px] font-semibold uppercase tracking-wider text-muted-foreground transition-colors hover:bg-muted/60 hover:text-foreground"
            >
              <span className="inline-flex items-center gap-1.5">
                {outlineOpen ? (
                  <ChevronDown size={13} aria-hidden="true" />
                ) : (
                  <ChevronRight size={13} aria-hidden="true" />
                )}
                Outline
              </span>
              {outline ? (
                <span className="font-mono text-[10px]">
                  {outline.stages.length} Stage
                </span>
              ) : null}
            </button>

            {outlineOpen ? (
              outlineLoading ? (
                <Skeleton className="h-24 w-full rounded-xl" />
              ) : outlineError ? (
                <AlertBanner
                  variant="destructive"
                  description={getApiErrorMessage(outlineError)}
                />
              ) : outline ? (
                (() => {
                  const branchesByStage = new Map<string, SubBranchOutline[]>();
                  for (const sb of outline.subBranches) {
                    const list = branchesByStage.get(sb.mainStageId) ?? [];
                    list.push(sb);
                    branchesByStage.set(sb.mainStageId, list);
                  }
                  const activeStageChapters = outline.chapters.filter(
                    (chapter) => chapter.mainStageId === activeStage?.id,
                  );

                  return (
                    <div className="space-y-3 px-1">
                      <div className="space-y-1.5">
                        <div className="flex items-center gap-1.5 text-[11px] font-medium text-muted-foreground">
                          <Layers size={12} aria-hidden="true" />
                          <span>Main Stages ({outline.stages.length})</span>
                          {outline.subBranches.length > 0 ? (
                            <span className="text-muted-foreground/80">
                              · {outline.subBranches.length} nhánh phụ
                            </span>
                          ) : null}
                        </div>
                        <div className="space-y-1.5">
                          {outline.stages.map((stage) => {
                            const isStageDirectActive =
                              activeStage?.id === stage.id && !activeBranch;
                            const isParentOfActiveBranch = Boolean(
                              activeBranch &&
                                activeBranch.mainStageId === stage.id,
                            );
                            const stageBranches =
                              branchesByStage.get(stage.id) ?? [];
                            const canCreateBranch = Boolean(
                              onCreateBranch && stage.status === "ACTIVE",
                            );

                            return (
                              <div key={stage.id} className="space-y-1">
                                <div className="flex items-center gap-1">
                                  <button
                                    type="button"
                                    onClick={() => onSelectStage(stage.id)}
                                    className={cn(
                                      "flex w-full cursor-pointer items-center justify-between gap-2 rounded-lg border px-2.5 py-1.5 text-left text-xs transition-colors",
                                      isStageDirectActive
                                        ? "border-primary/40 bg-primary/8 font-medium text-primary"
                                        : isParentOfActiveBranch
                                          ? "border-primary/25 bg-primary/[0.03] font-medium text-foreground hover:bg-primary/[0.06]"
                                          : "border-border/70 text-foreground hover:bg-muted/60",
                                    )}
                                  >
                                    <span className="min-w-0 truncate">
                                      #{stage.stageOrder} · {stage.title}
                                    </span>
                                    <Badge
                                      variant={
                                        stage.status === "ACTIVE"
                                          ? "success"
                                          : "secondary"
                                      }
                                      className="shrink-0 text-[10px]"
                                    >
                                      {stage.status}
                                    </Badge>
                                  </button>
                                  {onDeleteStage &&
                                    ["ACTIVE", "LOCKED_READONLY"].includes(
                                      stage.status,
                                    ) && (
                                      <Button
                                        type="button"
                                        variant="ghost"
                                        size="icon"
                                        aria-label={`Xóa Main Stage ${stage.title}`}
                                        onClick={() => onDeleteStage(stage)}
                                        className="shrink-0"
                                      >
                                        <Trash2 size={14} aria-hidden="true" />
                                      </Button>
                                    )}
                                </div>

                                {stageBranches.length > 0 || canCreateBranch ? (
                                  <ul
                                    aria-label={`Nhánh phụ của ${stage.title}`}
                                    className="ml-3.5 space-y-1 border-l-2 border-primary/25 pt-0.5 pl-3"
                                  >
                                    {stageBranches.map((sb) => {
                                      const isBranchActive =
                                        activeBranch?.id === sb.id;
                                      return (
                                        <li
                                          key={sb.id}
                                          className="relative before:pointer-events-none before:absolute before:top-1/2 before:-left-3 before:h-px before:w-2.5 before:-translate-y-1/2 before:bg-primary/35"
                                        >
                                          <button
                                            type="button"
                                            aria-pressed={isBranchActive}
                                            onClick={() => onSelectBranch(sb)}
                                            className={cn(
                                              "flex w-full cursor-pointer items-center gap-1.5 rounded-lg border px-2 py-1 text-left text-xs transition-colors",
                                              isBranchActive
                                                ? "border-primary/40 bg-primary/10 font-medium text-primary shadow-2xs"
                                                : "border-border/60 bg-surface/60 text-muted-foreground hover:border-border hover:bg-muted/60 hover:text-foreground",
                                            )}
                                          >
                                            <GitBranch
                                              size={12}
                                              className="shrink-0"
                                              aria-hidden="true"
                                            />
                                            <span className="min-w-0 truncate">
                                              {sb.title}
                                            </span>
                                          </button>
                                        </li>
                                      );
                                    })}
                                    {canCreateBranch ? (
                                      <li className="relative before:pointer-events-none before:absolute before:top-1/2 before:-left-3 before:h-px before:w-2.5 before:-translate-y-1/2 before:bg-primary/35">
                                        <button
                                          type="button"
                                          aria-label={`Tạo nhánh phụ cho ${stage.title}`}
                                          onClick={() =>
                                            onCreateBranch?.(stage)
                                          }
                                          className="flex w-full cursor-pointer items-center gap-1.5 rounded-lg border border-dashed border-border/80 px-2 py-1 text-left text-xs text-muted-foreground transition-colors hover:border-primary/40 hover:bg-primary/5 hover:text-primary"
                                        >
                                          <Plus
                                            size={12}
                                            className="shrink-0"
                                            aria-hidden="true"
                                          />
                                          <span className="truncate">
                                            Thêm nhánh phụ
                                          </span>
                                        </button>
                                      </li>
                                    ) : null}
                                  </ul>
                                ) : null}
                              </div>
                            );
                          })}
                        </div>
                      </div>

                      <div className="space-y-1.5 border-t border-border/70 pt-2">
                        <div className="flex items-center justify-between gap-2">
                          <div className="flex items-center gap-1.5 text-[11px] font-medium text-muted-foreground">
                            <BookOpen size={12} aria-hidden="true" />
                            <span>Chương ({activeStageChapters.length})</span>
                          </div>
                          {onManageChapters && (
                            <Button
                              size="sm"
                              variant="ghost"
                              className="h-6 px-2 text-[11px]"
                              onClick={onManageChapters}
                            >
                              Quản lý chương
                            </Button>
                          )}
                        </div>
                        {activeStageChapters.length === 0 ? (
                          <p className="text-[11px] text-muted-foreground">
                            Main Stage này chưa có chương.
                          </p>
                        ) : (
                          <ul className="space-y-1 text-xs text-muted-foreground">
                            {activeStageChapters.map((ch) => (
                              <li key={ch.id} className="truncate">
                                {ch.displayOrder}. {ch.title}
                              </li>
                            ))}
                          </ul>
                        )}
                      </div>
                    </div>
                  );
                })()
              ) : null
            ) : null}
          </section>
        ) : null}
      </div>

      <div className="shrink-0 border-t border-border p-2.5">
        <Link
          href={ROUTES.projectIntelligence(projectId)}
          className={cn(
            buttonVariants({ variant: "ghost", size: "sm" }),
            "w-full justify-start text-xs font-medium text-muted-foreground hover:text-foreground",
          )}
        >
          <SlidersHorizontal size={14} aria-hidden="true" />
          Project Intelligence
        </Link>
      </div>
    </div>
  );
}
