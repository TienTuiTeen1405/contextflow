"use client";

import { AlertTriangle, Cpu, Layers, Shield, Sparkles } from "lucide-react";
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
  if (isLoading) {
    return <Skeleton className="h-16 w-full rounded-xl" />;
  }

  if (error) {
    return (
      <AlertBanner
        variant="warning"
        title="Không thể tải Context Indicator"
        description={getApiErrorMessage(error)}
      />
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
    <div className="space-y-2.5 rounded-xl border border-border bg-muted/30 p-3 text-xs">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex flex-wrap items-center gap-2">
          <span className="inline-flex items-center gap-1 font-medium text-foreground">
            <Cpu size={14} className="text-primary" />
            Ngữ cảnh ước lượng:{" "}
            <span className="font-mono">
              {indicator.estimatedInputTokens.toLocaleString("vi-VN")} /{" "}
              {indicator.softCapTokens.toLocaleString("vi-VN")} tokens
            </span>{" "}
            <span className="text-muted-foreground">({percent}%)</span>
          </span>
          <Badge variant={tierVariant}>
            <Shield size={11} />
            Tier: {indicator.effectivePrivacyTier}
          </Badge>
        </div>

        <div className="flex flex-wrap items-center gap-1.5">
          {indicator.overBudget ? (
            <Badge variant="destructive">
              <AlertTriangle size={11} />
              Vượt ngân sách ngữ cảnh
            </Badge>
          ) : null}
          {indicator.rolloverSuggested ? (
            <Badge variant="warning">Đề xuất Rollover Stage</Badge>
          ) : null}
          {indicator.mixedTierWarning ? (
            <Badge variant="warning">Mixed-Tier Warning</Badge>
          ) : null}
          {indicator.pruningApplied ? (
            <Badge variant="secondary">Đã tỉa ngữ cảnh</Badge>
          ) : null}
          {indicator.historyTruncated ? (
            <Badge variant="secondary">Lịch sử đã rút gọn</Badge>
          ) : null}
        </div>
      </div>

      <div className="h-1.5 w-full overflow-hidden rounded-full bg-muted">
        <div
          className={cn(
            "h-full rounded-full transition-all duration-300",
            barColorClass,
          )}
          style={{ width: `${percent}%` }}
        />
      </div>

      <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-muted-foreground">
        <span className="inline-flex items-center gap-1">
          <Layers size={12} />
          Window: {indicator.activeWindowTurns}/{indicator.historyTurnsCount}{" "}
          turns
        </span>
        <span>
          Rules: {indicator.mandatoryRules} mandatory ·{" "}
          {indicator.overridableRules} overridable
        </span>
        <span className="inline-flex items-center gap-1">
          <Sparkles size={12} />
          Skills: {indicator.activeSkills}
        </span>
        <span>
          Personal AI: {indicator.personalIntelligenceEnabled ? "Bật" : "Tắt"} ·
          Project AI: {indicator.projectIntelligenceEnabled ? "Bật" : "Tắt"}
        </span>
      </div>
    </div>
  );
}
