"use client";

import { useEffect, useRef, useState } from "react";
import { ArrowRight, ExternalLink, Search } from "lucide-react";
import { AlertBanner, EmptyState, Skeleton } from "@/components/feedback";
import {
  Badge,
  Button,
  Dialog,
  DialogBody,
  DialogDescription,
  DialogHeader,
  DialogTitle,
  Input,
} from "@/components/ui";
import { getApiErrorMessage } from "@/lib/api/client";
import { cn } from "@/lib/utils";
import { useWorkspaceUi } from "@/store/workspace-ui.store";
import type { ProjectSearchType } from "../api/navigation.api";
import { useProjectSearch } from "../hooks/use-navigation";

export interface CommandPaletteSearchProps {
  userId: string;
  projectId: string;
  onNavigateConversation?: (
    conversationId: string,
    mainStageId: string | null,
  ) => void;
}

const SEARCH_TYPES: ProjectSearchType[] = [
  "TURN",
  "KB_ITEM",
  "SOT_RECORD",
  "CHAPTER",
];

export function CommandPaletteSearch({
  userId,
  projectId,
  onNavigateConversation,
}: CommandPaletteSearchProps) {
  const open = useWorkspaceUi((state) => state.commandPaletteOpen);
  const setOpen = useWorkspaceUi((state) => state.setCommandPaletteOpen);
  const openDualPane = useWorkspaceUi((state) => state.openDualPane);

  const [rawQuery, setRawQuery] = useState("");
  const [debouncedQuery, setDebouncedQuery] = useState("");
  const [selectedTypes, setSelectedTypes] = useState<ProjectSearchType[]>([]);
  const inputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    const handleKeyDown = (event: KeyboardEvent) => {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === "k") {
        event.preventDefault();
        setOpen(!useWorkspaceUi.getState().commandPaletteOpen);
      }
    };
    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [setOpen]);

  useEffect(() => {
    if (!open) return;
    const timer = setTimeout(() => {
      inputRef.current?.focus();
    }, 10);
    return () => clearTimeout(timer);
  }, [open]);

  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedQuery(rawQuery);
    }, 200);
    return () => clearTimeout(timer);
  }, [rawQuery]);

  const {
    data: searchResult,
    isLoading,
    error,
  } = useProjectSearch(
    userId,
    projectId,
    debouncedQuery,
    selectedTypes.length > 0 ? selectedTypes : undefined,
    20,
  );

  const toggleType = (type: ProjectSearchType) => {
    setSelectedTypes((prev) =>
      prev.includes(type) ? prev.filter((item) => item !== type) : [...prev, type],
    );
  };

  const hits = searchResult?.items ?? [];

  return (
    <Dialog open={open} onOpenChange={setOpen} className="max-w-2xl">
      <DialogHeader>
        <DialogTitle className="flex items-center gap-2">
          <Search size={18} className="text-primary" />
          Tìm kiếm toàn Project (Command Palette)
        </DialogTitle>
        <DialogDescription>
          Tìm theo từ khóa trên Turns, Knowledge Base, SoT Decisions và Chapters.
        </DialogDescription>
      </DialogHeader>

      <DialogBody className="max-h-[75vh] space-y-3.5 overflow-y-auto">
        <div className="relative">
          <Search
            size={15}
            className="pointer-events-none absolute top-3 left-3 text-muted-foreground"
          />
          <Input
            ref={inputRef}
            value={rawQuery}
            onChange={(event) => setRawQuery(event.target.value)}
            placeholder="Nhập từ khóa tìm kiếm trong project..."
            className="pl-9"
          />
        </div>

        <div className="flex flex-wrap items-center gap-1.5">
          <button
            type="button"
            onClick={() => setSelectedTypes([])}
            className={cn(
              "cursor-pointer rounded-full border px-2.5 py-0.5 text-xs font-medium",
              selectedTypes.length === 0
                ? "border-primary bg-primary/10 text-primary"
                : "border-border text-muted-foreground hover:text-foreground",
            )}
          >
            Tất cả
          </button>
          {SEARCH_TYPES.map((type) => {
            const active = selectedTypes.includes(type);
            return (
              <button
                key={type}
                type="button"
                onClick={() => toggleType(type)}
                className={cn(
                  "cursor-pointer rounded-full border px-2.5 py-0.5 text-xs font-medium",
                  active
                    ? "border-primary bg-primary/10 text-primary"
                    : "border-border text-muted-foreground hover:text-foreground",
                )}
              >
                {type}
              </button>
            );
          })}
        </div>

        {!debouncedQuery.trim() ? (
          <EmptyState
            icon={<Search size={20} />}
            title="Nhập từ khóa để bắt đầu tìm kiếm"
            description="Hỗ trợ phím tắt Ctrl+K (hoặc Cmd+K) ở bất kỳ đâu trong workspace."
          />
        ) : isLoading ? (
          <div className="space-y-2">
            <Skeleton className="h-20 w-full rounded-xl" />
            <Skeleton className="h-20 w-full rounded-xl" />
          </div>
        ) : error ? (
          <AlertBanner
            variant="destructive"
            title="Không thể tìm kiếm"
            description={getApiErrorMessage(error)}
          />
        ) : hits.length === 0 ? (
          <EmptyState
            icon={<Search size={20} />}
            title="Không tìm thấy kết quả phù hợp"
            description={`Không có mục hoạt động nào khớp với "${debouncedQuery.trim()}".`}
          />
        ) : (
          <div className="space-y-2">
            {hits.map((hit) => (
              <div
                key={`${hit.type}-${hit.id}`}
                className="space-y-2 rounded-xl border border-border bg-surface p-3 text-xs"
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex flex-wrap items-center gap-1.5">
                    <Badge variant="outline">{hit.type}</Badge>
                    {hit.sourceKind ? (
                      <Badge variant="secondary">{hit.sourceKind}</Badge>
                    ) : null}
                    <span className="font-mono text-[10px] text-muted-foreground">
                      rev.{hit.sourceRevision}
                    </span>
                  </div>
                  <span className="text-[11px] text-muted-foreground">
                    {new Date(hit.updatedAt).toLocaleString("vi-VN")}
                  </span>
                </div>

                {hit.title ? (
                  <div className="text-sm font-semibold text-foreground">
                    {hit.title}
                  </div>
                ) : null}

                <p className="whitespace-pre-wrap leading-relaxed text-muted-foreground">
                  {hit.snippet}
                </p>

                <div className="flex flex-wrap items-center justify-end gap-1.5 border-t border-border pt-2">
                  {hit.conversationId && onNavigateConversation ? (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={() => {
                        onNavigateConversation(
                          hit.conversationId!,
                          hit.mainStageId ?? null,
                        );
                        setOpen(false);
                      }}
                    >
                      <ArrowRight size={12} />
                      Đi tới hội thoại
                    </Button>
                  ) : null}
                  {hit.sourceKind ? (
                    <Button
                      type="button"
                      size="sm"
                      onClick={() => {
                        openDualPane(hit.sourceKind!, hit.id);
                        setOpen(false);
                      }}
                    >
                      <ExternalLink size={12} />
                      Mở Dual-Pane
                    </Button>
                  ) : null}
                </div>
              </div>
            ))}
          </div>
        )}
      </DialogBody>
    </Dialog>
  );
}
