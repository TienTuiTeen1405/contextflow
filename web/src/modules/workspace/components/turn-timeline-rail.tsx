"use client";

import { useRef, useState } from "react";
import { Pin } from "lucide-react";
import { cn } from "@/lib/utils";
import { parseSotSuggestionFromReply } from "@/modules/knowledge";
import type { Turn } from "../api/chat.api";

export interface TurnTimelineRailProps {
  turns: Turn[];
  activeTurnId?: string;
  pinnedTurnId?: string | null;
  onSelectTurn: (turnId: string) => void;
}

function getUserPreview(turn: Turn): string {
  const joined = turn.userContentBlocks
    .filter(
      (block): block is Extract<Turn["userContentBlocks"][number], { type: "TEXT" }> =>
        block.type === "TEXT",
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

function formatTurnTimestamp(iso: string): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return "";
  return date.toLocaleString("vi-VN", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
}

export function TurnTimelineRail({
  turns,
  activeTurnId,
  pinnedTurnId,
  onSelectTurn,
}: TurnTimelineRailProps) {
  const navRef = useRef<HTMLElement>(null);
  const railRef = useRef<HTMLDivElement>(null);
  const [hovered, setHovered] = useState<{ index: number; top: number } | null>(
    null,
  );

  if (turns.length === 0) return null;

  const effectiveActiveTurnId =
    activeTurnId && turns.some((turn) => turn.id === activeTurnId)
      ? activeTurnId
      : turns[turns.length - 1]?.id;

  const showPreview = (index: number, target: HTMLElement) => {
    const navEl = navRef.current;
    if (!navEl) {
      setHovered({ index, top: 64 });
      return;
    }
    const navRect = navEl.getBoundingClientRect();
    const targetRect = target.getBoundingClientRect();
    const navHeight = navRect.height || 128;
    const rawCenter =
      targetRect.height > 0
        ? targetRect.top - navRect.top + targetRect.height / 2
        : 64;
    const clampedTop = Math.min(
      Math.max(rawCenter, 64),
      Math.max(64, navHeight - 64),
    );
    setHovered({ index, top: clampedTop });
  };

  const hoveredTurn = hovered !== null ? turns[hovered.index] : undefined;

  return (
    <nav
      ref={navRef}
      aria-label="Điều hướng nhanh các lượt chat"
      onMouseLeave={() => setHovered(null)}
      className="pointer-events-none absolute top-3 bottom-3 left-1.5 z-20 hidden w-7 flex-col justify-center sm:flex"
    >
      <div
        ref={railRef}
        className="pointer-events-auto max-h-full overflow-y-auto py-1 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden"
      >
        <div className="flex flex-col items-center gap-0.5">
          {turns.map((turn, index) => {
            const isActive = turn.id === effectiveActiveTurnId;
            const isPinned = Boolean(pinnedTurnId && pinnedTurnId === turn.id);
            const isHovered = hovered?.index === index;
            const userPreview = getUserPreview(turn);

            return (
              <button
                key={turn.id}
                type="button"
                aria-label={`Lượt ${index + 1} / ${turns.length}: ${userPreview.slice(0, 80)}${isPinned ? " (Đã ghim)" : ""}`}
                aria-current={isActive ? "step" : undefined}
                onMouseEnter={(event) => showPreview(index, event.currentTarget)}
                onFocus={(event) => showPreview(index, event.currentTarget)}
                onBlur={(event) => {
                  const next = event.relatedTarget as Node | null;
                  if (!next || !navRef.current?.contains(next)) {
                    setHovered(null);
                  }
                }}
                onClick={() => onSelectTurn(turn.id)}
                className="flex h-3.5 w-6 cursor-pointer items-center justify-center rounded-full focus-visible:ring-2 focus-visible:ring-primary/50 focus-visible:outline-none"
              >
                <span
                  aria-hidden="true"
                  className={cn(
                    "transition-all",
                    isActive && isPinned
                      ? "h-2.5 w-2.5 rounded-full bg-amber-500 ring-2 ring-amber-500/35"
                      : isActive
                        ? "h-2 w-2 rounded-full bg-primary ring-2 ring-primary/25"
                        : isPinned
                          ? "h-2 w-2 rounded-full bg-amber-500/90"
                          : isHovered
                            ? "h-2 w-2 rounded-full bg-foreground/75"
                            : "h-1.5 w-1.5 rounded-full bg-muted-foreground/35",
                  )}
                />
              </button>
            );
          })}
        </div>
      </div>

      {hovered !== null && hoveredTurn ? (
        <div
          role="tooltip"
          style={{ top: hovered.top, transform: "translateY(-50%)" }}
          className="pointer-events-none absolute left-8 z-30 w-80 max-w-[min(20rem,calc(100vw-6rem))] rounded-xl border border-border bg-surface/95 p-3.5 text-left shadow-lg backdrop-blur-xs"
        >
          <div className="flex items-start justify-between gap-2">
            <p className="line-clamp-2 text-sm leading-snug font-semibold text-foreground">
              {getUserPreview(hoveredTurn)}
            </p>
            {pinnedTurnId && pinnedTurnId === hoveredTurn.id ? (
              <span className="inline-flex shrink-0 items-center gap-1 rounded-full bg-amber-500/15 px-1.5 py-0.5 text-[10px] font-medium text-amber-700 dark:text-amber-300">
                <Pin size={10} aria-hidden="true" />
                Đã ghim
              </span>
            ) : null}
          </div>
          <p className="mt-1.5 line-clamp-3 text-xs leading-relaxed text-muted-foreground">
            {getAssistantPreview(hoveredTurn) || "Đang chờ phản hồi…"}
          </p>
          <div className="mt-2.5 flex items-center justify-between gap-2 text-[11px] text-muted-foreground">
            <span>
              {hovered.index + 1} / {turns.length} · Turn #{hoveredTurn.sequenceNo}
            </span>
            <span>{formatTurnTimestamp(hoveredTurn.createdAt)}</span>
          </div>
        </div>
      ) : null}
    </nav>
  );
}
