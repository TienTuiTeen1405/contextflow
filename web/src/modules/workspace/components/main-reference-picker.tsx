"use client";

import { AtSign, BookOpen, Check, Layers, MessageSquare } from "lucide-react";
import { AlertBanner, EmptyState, Skeleton } from "@/components/feedback";
import {
  Badge,
  Button,
  Dialog,
  DialogBody,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui";
import { getApiErrorMessage } from "@/lib/api/client";
import { cn } from "@/lib/utils";
import { useMainReferenceCandidates } from "@/modules/knowledge";
import type { MainReference } from "../api/chat.api";

export interface SelectedMainRefItem {
  ref: MainReference;
  label: string;
}

export interface MainReferencePickerProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  userId: string;
  projectId: string;
  conversationId: string;
  selectedRefs: MainReference[];
  onToggleRef: (ref: MainReference, label: string) => void;
}

export function isSameMainReference(
  a: MainReference,
  b: MainReference,
): boolean {
  if (a.granularity !== b.granularity) return false;
  if (a.targetStageId !== b.targetStageId) return false;
  return (
    (a.targetChapterId ?? null) === (b.targetChapterId ?? null) &&
    (a.targetTurnId ?? null) === (b.targetTurnId ?? null)
  );
}

export function MainReferencePicker({
  open,
  onOpenChange,
  userId,
  projectId,
  conversationId,
  selectedRefs,
  onToggleRef,
}: MainReferencePickerProps) {
  const {
    data: candidates,
    isLoading,
    error,
  } = useMainReferenceCandidates(userId, projectId, conversationId);

  const stages = candidates?.stages ?? [];
  const isSelected = (candidate: MainReference) =>
    selectedRefs.some((item) => isSameMainReference(item, candidate));

  return (
    <Dialog open={open} onOpenChange={onOpenChange} className="max-w-2xl">
      <DialogHeader>
        <DialogTitle className="flex items-center gap-2">
          <AtSign size={18} className="text-primary" />
          Chọn tham chiếu @Main (Explicit Reference)
        </DialogTitle>
        <DialogDescription>
          Gắn toàn bộ Stage, Chapter hoặc một Turn cụ thể vào lượt chat hiện
          tại để mô hình đối chiếu chính xác.
        </DialogDescription>
      </DialogHeader>

      <DialogBody className="max-h-[65vh] space-y-3 overflow-y-auto">
        {isLoading ? (
          <div className="space-y-2">
            <Skeleton className="h-24 w-full rounded-xl" />
            <Skeleton className="h-24 w-full rounded-xl" />
          </div>
        ) : error ? (
          <AlertBanner
            variant="destructive"
            title="Không thể tải danh sách @Main"
            description={getApiErrorMessage(error)}
          />
        ) : stages.length === 0 ? (
          <EmptyState
            icon={<Layers size={20} />}
            title="Chưa có ứng viên @Main"
            description="Hội thoại hiện tại chưa có dữ liệu Stage/Chapter/Turn để tham chiếu."
          />
        ) : (
          <div className="space-y-3">
            {stages.map((stage) => {
              const stageRef: MainReference = {
                granularity: "STAGE",
                targetStageId: stage.id,
              };
              const stageChecked = isSelected(stageRef);
              const stageLabel = `Stage #${stage.stageOrder}: ${stage.title}`;

              return (
                <div
                  key={stage.id}
                  className="space-y-2 rounded-xl border border-border bg-surface p-3 text-xs"
                >
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex items-center gap-2">
                      <Layers size={14} className="text-primary" />
                      <span className="font-semibold text-foreground">
                        {stageLabel}
                      </span>
                      <Badge
                        variant={
                          stage.status === "ACTIVE" ? "success" : "secondary"
                        }
                      >
                        {stage.status}
                      </Badge>
                    </div>
                    <Button
                      type="button"
                      variant={stageChecked ? "default" : "outline"}
                      size="sm"
                      onClick={() => onToggleRef(stageRef, stageLabel)}
                    >
                      {stageChecked ? <Check size={12} /> : null}
                      {stageChecked ? "Đã chọn Stage" : "Chọn cả Stage"}
                    </Button>
                  </div>

                  {stage.chapters.length > 0 ? (
                    <div className="space-y-1.5 border-t border-border pt-2">
                      <div className="flex items-center gap-1 font-medium text-muted-foreground">
                        <BookOpen size={12} />
                        Chapters ({stage.chapters.length})
                      </div>
                      <div className="flex flex-wrap gap-1.5">
                        {stage.chapters.map((chapter) => {
                          const chapterRef: MainReference = {
                            granularity: "CHAPTER",
                            targetStageId: stage.id,
                            targetChapterId: chapter.id,
                          };
                          const checked = isSelected(chapterRef);
                          const label = `Ch.${chapter.displayOrder}: ${chapter.title}`;
                          return (
                            <button
                              key={chapter.id}
                              type="button"
                              onClick={() => onToggleRef(chapterRef, label)}
                              className={cn(
                                "inline-flex cursor-pointer items-center gap-1 rounded-lg border px-2.5 py-1 text-left transition-colors",
                                checked
                                  ? "border-primary bg-primary/10 font-medium text-primary"
                                  : "border-border hover:bg-muted/50",
                              )}
                            >
                              {checked ? <Check size={11} /> : null}
                              <span>{label}</span>
                            </button>
                          );
                        })}
                      </div>
                    </div>
                  ) : null}

                  {stage.turns.length > 0 ? (
                    <div className="space-y-1.5 border-t border-border pt-2">
                      <div className="flex items-center gap-1 font-medium text-muted-foreground">
                        <MessageSquare size={12} />
                        Turns ({stage.turns.length})
                      </div>
                      <div className="space-y-1">
                        {stage.turns.map((turn) => {
                          const turnRef: MainReference = {
                            granularity: "TURN",
                            targetStageId: stage.id,
                            targetTurnId: turn.id,
                          };
                          const checked = isSelected(turnRef);
                          const label = `Stage #${stage.stageOrder} · Turn #${turn.sequenceNo}`;
                          return (
                            <button
                              key={turn.id}
                              type="button"
                              onClick={() => onToggleRef(turnRef, label)}
                              className={cn(
                                "flex w-full cursor-pointer items-start justify-between gap-2 rounded-lg border px-2.5 py-1.5 text-left transition-colors",
                                checked
                                  ? "border-primary bg-primary/10"
                                  : "border-border hover:bg-muted/50",
                              )}
                            >
                              <div className="min-w-0 flex-1">
                                <div className="font-medium text-foreground">
                                  Turn #{turn.sequenceNo}{" "}
                                  <span className="font-mono text-[10px] text-muted-foreground">
                                    rev.{turn.sourceRevision}
                                  </span>
                                </div>
                                <div className="truncate text-muted-foreground">
                                  {turn.previewSnippet}
                                </div>
                              </div>
                              {checked ? (
                                <Check
                                  size={14}
                                  className="mt-0.5 shrink-0 text-primary"
                                />
                              ) : null}
                            </button>
                          );
                        })}
                      </div>
                    </div>
                  ) : null}
                </div>
              );
            })}
          </div>
        )}
      </DialogBody>

      <DialogFooter>
        <Button type="button" onClick={() => onOpenChange(false)}>
          Xong ({selectedRefs.length} đã chọn)
        </Button>
      </DialogFooter>
    </Dialog>
  );
}
