"use client";

import { useState } from "react";
import {
  AlertTriangle,
  ChevronDown,
  ChevronUp,
  Cpu,
  Layers,
  Shield,
  Sparkles,
} from "lucide-react";
import { AlertBanner, Skeleton } from "@/components/feedback";
import { Badge } from "@/components/ui";
import { getApiErrorMessage } from "@/lib/api/client";
import { cn } from "@/lib/utils";
import type { ContextIndicatorView } from "../api/chat.api";

export interface ContextIndicatorBarProps {
  indicator?: ContextIndicatorView;
  isLoading: boolean;
  error?: unknown;
}

export function ContextIndicatorBar({
  indicator,
  isLoading,
  error,
}: ContextIndicatorBarProps) {
  const [expanded, setExpanded] = useState(false);

  if (isLoading) {
    return <Skeleton className="h-9 w-full rounded-none" />;
  }

  if (error) {
    return (
      <div className="border-b border-border/70 bg-background/60 px-4 py-2 sm:px-6">
        <div className="mx-auto w-full max-w-4xl">
          <AlertBanner
            variant="warning"
            title="Không thể tải Context Indicator"
            description={getApiErrorMessage(error)}
          />
        </div>
      </div>
    );
  }

  if (!indicator) {
    return null;
  }

  const cap = indicator.softCapTokens > 0 ? indicator.softCapTokens : 1;
  const ratio = indicator.estimatedInputTokens / cap;
  const percent = Math.min(100, Math.round(ratio * 100));
  const isWarning = ratio >= 0.8 || indicator.rolloverSuggested;

  const barColorClass = indicator.overBudget
    ? "bg-red-500"
    : isWarning
      ? "bg-amber-500"
      : "bg-primary";

  const tierVariant =
    indicator.effectivePrivacyTier === "PAID"
      ? "success"
      : indicator.effectivePrivacyTier === "FREE"
        ? "warning"
        : "secondary";

  return (
    <div className="border-b border-border/70 bg-background/60 text-xs">
      <div className="mx-auto w-full max-w-4xl px-4 py-1.5 sm:px-6">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex min-w-0 flex-wrap items-center gap-2">
            <Cpu size={13} className="shrink-0 text-primary" aria-hidden="true" />
            <div
              className="h-1.5 w-16 shrink-0 overflow-hidden rounded-full bg-muted"
              aria-hidden="true"
            >
              <div
                className={cn(
                  "h-full rounded-full transition-all duration-300 motion-reduce:transition-none",
                  barColorClass,
                )}
                style={{ width: `${percent}%` }}
              />
            </div>
            <span className="font-mono text-[11px] text-foreground">
              {indicator.estimatedInputTokens.toLocaleString("vi-VN")} /{" "}
              {indicator.softCapTokens.toLocaleString("vi-VN")} tokens{" "}
              <span className="text-muted-foreground">({percent}%)</span>
            </span>

            <Badge variant={tierVariant} className="shrink-0">
              <Shield size={11} aria-hidden="true" />
              Tier: {indicator.effectivePrivacyTier}
            </Badge>

            {indicator.overBudget ? (
              <Badge variant="destructive" className="shrink-0">
                <AlertTriangle size={11} aria-hidden="true" />
                Vượt ngân sách
              </Badge>
            ) : null}
            {indicator.rolloverSuggested ? (
              <Badge variant="warning" className="shrink-0">
                Đề xuất Rollover Stage
              </Badge>
            ) : null}
            {indicator.mixedTierWarning ? (
              <Badge variant="warning" className="shrink-0">
                Mixed-Tier Warning
              </Badge>
            ) : null}
          </div>

          <button
            type="button"
            aria-expanded={expanded}
            onClick={() => setExpanded((prev) => !prev)}
            className="inline-flex shrink-0 cursor-pointer items-center gap-1 rounded-md px-2 py-1 text-[11px] font-medium text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
          >
            <span>Chi tiết</span>
            {expanded ? (
              <ChevronUp size={13} aria-hidden="true" />
            ) : (
              <ChevronDown size={13} aria-hidden="true" />
            )}
          </button>
        </div>

        {expanded ? (
          <div className="mt-2 flex flex-wrap items-center gap-x-4 gap-y-1.5 border-t border-border/60 pt-2 text-[11px] text-muted-foreground">
            <span className="inline-flex items-center gap-1">
              <Layers size={12} aria-hidden="true" />
              Window: {indicator.activeWindowTurns}/{indicator.historyTurnsCount}{" "}
              turns
            </span>
            <span>
              Rules: {indicator.mandatoryRules} mandatory ·{" "}
              {indicator.overridableRules} overridable
            </span>
            <span className="inline-flex items-center gap-1">
              <Sparkles size={12} aria-hidden="true" />
              Skills: {indicator.activeSkills}
            </span>
            <span>
              Personal AI:{" "}
              {indicator.personalIntelligenceEnabled ? "Bật" : "Tắt"} · Project
              AI: {indicator.projectIntelligenceEnabled ? "Bật" : "Tắt"}
            </span>
            {indicator.pruningApplied ? (
              <Badge variant="secondary">Đã tỉa ngữ cảnh</Badge>
            ) : null}
            {indicator.historyTruncated ? (
              <Badge variant="secondary">Lịch sử đã rút gọn</Badge>
            ) : null}
          </div>
        ) : null}
      </div>
    </div>
  );
}
