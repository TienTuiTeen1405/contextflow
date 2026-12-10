"use client";

import { useState } from "react";
import {
  ArrowUpRight,
  PanelLeftClose,
  PanelLeftOpen,
  Pin,
  PinOff,
  Quote,
  X,
} from "lucide-react";
import { Badge, Button } from "@/components/ui";
import { MarkdownContent } from "@/components/ui/markdown-content";
import { parseSotSuggestionFromReply } from "@/modules/knowledge";
import type { Turn } from "../api/chat.api";

export interface PinnedTurnPanelProps {
  turn: Turn;
  onJumpToTurn: (turnId: string) => void;
  onUnpin: () => void;
}

function getUserText(turn: Turn): string {
  return turn.userContentBlocks
    .filter(
      (
        block,
      ): block is Extract<
        Turn["userContentBlocks"][number],
        { type: "TEXT" }
      > => block.type === "TEXT",
    )
    .map((block) => block.text)
    .join("\n")
    .trim();
}

export function PinnedTurnPanel({
  turn,
  onJumpToTurn,
  onUnpin,
}: PinnedTurnPanelProps) {
  const [collapsed, setCollapsed] = useState(false);
  const userText = getUserText(turn);
  const { cleanMarkdown } = parseSotSuggestionFromReply(turn.assistantText);

  if (collapsed) {
    return (
      <aside
        aria-label="Tin nhắn đã ghim"
        className="flex shrink-0 items-center justify-between gap-2 border-b border-border/70 bg-amber-500/[0.04] px-3 py-1.5 md:w-10 md:flex-col md:justify-start md:border-r md:border-b-0 md:px-0 md:py-3"
      >
        <Button
          type="button"
          size="icon"
          variant="ghost"
          aria-label="Mở tin nhắn đã ghim"
          title="Mở tin nhắn đã ghim"
          onClick={() => setCollapsed(false)}
          className="h-8 w-8 text-amber-700 hover:bg-amber-500/10 hover:text-amber-800 dark:text-amber-300"
        >
          <PanelLeftOpen size={15} aria-hidden="true" />
        </Button>
        <div className="flex items-center gap-1.5 text-[11px] font-medium text-amber-800 md:flex-col dark:text-amber-300">
          <Pin size={13} aria-hidden="true" />
          <span className="font-mono">#{turn.sequenceNo}</span>
        </div>
        <Button
          type="button"
          size="icon"
          variant="ghost"
          aria-label={`Bỏ ghim Turn #${turn.sequenceNo}`}
          title="Bỏ ghim"
          onClick={onUnpin}
          className="h-7 w-7 text-muted-foreground hover:text-foreground"
        >
          <PinOff size={13} aria-hidden="true" />
        </Button>
      </aside>
    );
  }

  return (
    <aside
      aria-label="Tin nhắn đã ghim"
      className="flex max-h-60 shrink-0 flex-col border-b border-border/70 bg-amber-500/[0.03] md:max-h-none md:w-[290px] md:border-r md:border-b-0 xl:w-[320px]"
    >
      <header className="flex shrink-0 items-center justify-between gap-2 border-b border-border/70 bg-surface/90 px-3 py-2">
        <div className="flex min-w-0 items-center gap-1.5">
          <Pin
            size={13}
            aria-hidden="true"
            className="shrink-0 text-amber-600 dark:text-amber-400"
          />
          <span className="truncate text-xs font-semibold text-foreground">
            Đã ghim
          </span>
          <Badge
            variant="outline"
            className="shrink-0 border-amber-500/30 font-mono text-[10px]"
          >
            Turn #{turn.sequenceNo}
          </Badge>
        </div>

        <div className="flex shrink-0 items-center gap-0.5">
          <Button
            type="button"
            size="icon"
            variant="ghost"
            aria-label={`Đi tới Turn #${turn.sequenceNo}`}
            title="Cuộn khung chat tới lượt này"
            onClick={() => onJumpToTurn(turn.id)}
            className="h-7 w-7 text-muted-foreground hover:text-foreground"
          >
            <ArrowUpRight size={13} aria-hidden="true" />
          </Button>
          <Button
            type="button"
            size="icon"
            variant="ghost"
            aria-label="Thu gọn tin nhắn đã ghim"
            title="Thu gọn"
            onClick={() => setCollapsed(true)}
            className="h-7 w-7 text-muted-foreground hover:text-foreground"
          >
            <PanelLeftClose size={13} aria-hidden="true" />
          </Button>
          <Button
            type="button"
            size="icon"
            variant="ghost"
            aria-label={`Bỏ ghim Turn #${turn.sequenceNo}`}
            title="Bỏ ghim"
            onClick={onUnpin}
            className="h-7 w-7 text-muted-foreground hover:text-foreground"
          >
            <X size={13} aria-hidden="true" />
          </Button>
        </div>
      </header>

      <div className="min-h-0 flex-1 space-y-3 overflow-y-auto px-3 py-3">
        <div className="space-y-1.5 rounded-xl border border-primary/15 bg-primary/[0.06] px-3 py-2 text-xs leading-relaxed text-foreground">
          {userText ? (
            <p className="wrap-anywhere whitespace-pre-wrap">{userText}</p>
          ) : null}
          {turn.quotes.length > 0 ? (
            <div className="inline-flex items-center gap-1 rounded-md border border-border/80 bg-surface px-1.5 py-0.5 text-[11px] text-muted-foreground">
              <Quote size={10} aria-hidden="true" />
              <span>{turn.quotes.length} trích dẫn</span>
            </div>
          ) : null}
        </div>

        <div className="space-y-1.5">
          <div className="flex items-center gap-1.5 text-[11px] text-muted-foreground">
            <span className="font-semibold text-foreground">ContextFlow AI</span>
            <span>·</span>
            <span>{new Date(turn.createdAt).toLocaleString("vi-VN")}</span>
          </div>
          <MarkdownContent
            content={cleanMarkdown}
            className="text-xs leading-relaxed"
          />
        </div>
      </div>
    </aside>
  );
}
