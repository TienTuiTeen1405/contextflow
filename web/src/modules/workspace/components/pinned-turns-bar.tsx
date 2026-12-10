"use client";

import { useState } from "react";
import { ChevronDown, ChevronUp, Pin, PinOff, X } from "lucide-react";
import { Badge, Button } from "@/components/ui";
import { parseSotSuggestionFromReply } from "@/modules/knowledge";
import type { Turn } from "../api/chat.api";

export interface PinnedTurnsBarProps {
  pinnedTurns: Turn[];
  onSelectTurn: (turnId: string) => void;
  onUnpin: (turnId: string) => void;
}

function getUserPreview(turn: Turn): string {
  const joined = turn.userContentBlocks
    .filter(
      (
        block,
      ): block is Extract<
        Turn["userContentBlocks"][number],
        { type: "TEXT" }
      > => block.type === "TEXT",
    )
    .map((block) => block.text)
    .join(" ")
    .replace(/\s+/g, " ")
    .trim();
  return joined || "Trích dẫn";
}

function getAssistantPreview(turn: Turn): string {
  const { cleanMarkdown } = parseSotSuggestionFromReply(turn.assistantText);
  return cleanMarkdown
    .replace(/```[\s\S]*?```/g, " ")
    .replace(/^#{1,6}\s+/gm, "")
    .replace(/^\s*[-*]\s+/gm, "")
    .replace(/(\*\*|__|~~|`)/g, "")
    .replace(/\s+/g, " ")
    .trim();
}

export function PinnedTurnsBar({
  pinnedTurns,
  onSelectTurn,
  onUnpin,
}: PinnedTurnsBarProps) {
  const [expanded, setExpanded] = useState(false);

  if (pinnedTurns.length === 0) return null;

  const latestPinned = pinnedTurns[0];
  const isExpanded = expanded && pinnedTurns.length > 1;

  return (
    <section
      aria-label="Tin nhắn đã ghim"
      className="border-b border-border/70 bg-amber-500/[0.05]"
    >
      <div className="mx-auto max-w-4xl px-4 py-2 sm:px-6">
        <div className="flex items-center justify-between gap-2">
          <button
            type="button"
            onClick={() => onSelectTurn(latestPinned.id)}
            className="flex min-w-0 flex-1 cursor-pointer items-center gap-2 rounded-lg px-1.5 py-1 text-left transition-colors hover:bg-amber-500/10"
          >
            <Pin
              size={13}
              aria-hidden="true"
              className="shrink-0 text-amber-600 dark:text-amber-400"
            />
            <span className="shrink-0 text-xs font-semibold text-amber-800 dark:text-amber-300">
              Đã ghim ({pinnedTurns.length})
            </span>
            <Badge
              variant="outline"
              className="shrink-0 border-amber-500/30 bg-surface font-mono text-[10px]"
            >
              #{latestPinned.sequenceNo}
            </Badge>
            <span className="min-w-0 truncate text-xs text-foreground">
              {getUserPreview(latestPinned)}
            </span>
          </button>

          <div className="flex shrink-0 items-center gap-1">
            {pinnedTurns.length > 1 ? (
              <Button
                type="button"
                size="sm"
                variant="ghost"
                aria-expanded={isExpanded}
                onClick={() => setExpanded((prev) => !prev)}
                className="h-7 gap-1 px-2 text-xs text-muted-foreground hover:text-foreground"
              >
                {isExpanded ? (
                  <>
                    <ChevronUp size={13} aria-hidden="true" />
                    Thu gọn
                  </>
                ) : (
                  <>
                    <ChevronDown size={13} aria-hidden="true" />
                    Xem tất cả
                  </>
                )}
              </Button>
            ) : (
              <Button
                type="button"
                size="icon"
                variant="ghost"
                aria-label={`Bỏ ghim Turn #${latestPinned.sequenceNo}`}
                title="Bỏ ghim"
                onClick={() => onUnpin(latestPinned.id)}
                className="h-7 w-7 text-muted-foreground hover:text-foreground"
              >
                <X size={13} aria-hidden="true" />
              </Button>
            )}
          </div>
        </div>

        {isExpanded ? (
          <div className="mt-2 max-h-56 space-y-1.5 overflow-y-auto border-t border-border/60 pt-2">
            {pinnedTurns.map((turn) => {
              const assistantPreview = getAssistantPreview(turn);
              return (
                <div
                  key={turn.id}
                  className="flex items-start justify-between gap-2 rounded-lg border border-border/60 bg-surface/90 p-2 transition-colors hover:border-amber-500/40"
                >
                  <button
                    type="button"
                    onClick={() => {
                      onSelectTurn(turn.id);
                      setExpanded(false);
                    }}
                    className="min-w-0 flex-1 cursor-pointer text-left"
                  >
                    <div className="flex items-center gap-1.5">
                      <Badge
                        variant="outline"
                        className="shrink-0 font-mono text-[10px]"
                      >
                        Turn #{turn.sequenceNo}
                      </Badge>
                      <span className="min-w-0 truncate text-xs font-semibold text-foreground">
                        {getUserPreview(turn)}
                      </span>
                    </div>
                    {assistantPreview ? (
                      <p className="mt-1 line-clamp-1 text-[11px] text-muted-foreground">
                        {assistantPreview}
                      </p>
                    ) : null}
                  </button>
                  <Button
                    type="button"
                    size="sm"
                    variant="ghost"
                    aria-label={`Bỏ ghim Turn #${turn.sequenceNo}`}
                    onClick={() => onUnpin(turn.id)}
                    className="h-7 shrink-0 gap-1 px-2 text-[11px] text-muted-foreground hover:text-foreground"
                  >
                    <PinOff size={12} aria-hidden="true" />
                    Bỏ ghim
                  </Button>
                </div>
              );
            })}
          </div>
        ) : null}
      </div>
    </section>
  );
}
