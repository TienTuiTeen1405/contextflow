import type { SotDecisionView } from "../api/sot.api";

export interface SotSuggestionDraft {
  action: "CREATE" | "SUPERSEDE";
  title: string;
  scopeDescription: string;
  decisionContent: string;
  rationale: string;
  targetTitle?: string | null;
}

export interface ParsedSotReply {
  cleanMarkdown: string;
  suggestion: SotSuggestionDraft | null;
  hasIncompleteSuggestionBlock: boolean;
}

const COMPLETE_SOT_FENCE_RE =
  /```sot-suggestion[ \t]*\r?\n([\s\S]*?)\r?\n?[ \t]*```/i;
const INCOMPLETE_SOT_FENCE_RE = /```sot-suggestion[\s\S]*$/i;
const COMPLETE_CONFLICT_NOTICE_RE =
  /<source_conflict_notice>[\s\S]*?<\/source_conflict_notice>/gi;
const INCOMPLETE_CONFLICT_NOTICE_RE = /<source_conflict_notice[\s\S]*$/i;

function stripInternalXmlNotices(text: string): string {
  return text
    .replace(COMPLETE_CONFLICT_NOTICE_RE, "")
    .replace(INCOMPLETE_CONFLICT_NOTICE_RE, "")
    .replace(/\n{3,}/g, "\n\n")
    .trim();
}

function readNonEmptyString(value: unknown): string {
  return typeof value === "string" ? value.trim() : "";
}

export function parseSotSuggestionFromReply(text: string): ParsedSotReply {
  const sanitizedText = stripInternalXmlNotices(text);
  const completeMatch = COMPLETE_SOT_FENCE_RE.exec(sanitizedText);
  if (completeMatch) {
    try {
      const parsed = JSON.parse(completeMatch[1].trim()) as Record<
        string,
        unknown
      >;
      const title = readNonEmptyString(parsed.title);
      const decisionContent = readNonEmptyString(parsed.decisionContent);
      if (!title || !decisionContent) {
        return {
          cleanMarkdown: sanitizedText,
          suggestion: null,
          hasIncompleteSuggestionBlock: false,
        };
      }
      const scopeDescription =
        readNonEmptyString(parsed.scopeDescription) || "Toàn dự án";
      const rationale = readNonEmptyString(parsed.rationale);
      const targetTitle = readNonEmptyString(parsed.targetTitle) || null;
      const action =
        parsed.action === "SUPERSEDE" ? "SUPERSEDE" : "CREATE";

      const before = sanitizedText.slice(0, completeMatch.index).trimEnd();
      const after = sanitizedText
        .slice(completeMatch.index + completeMatch[0].length)
        .trimStart();
      const cleanMarkdown = [before, after].filter(Boolean).join("\n\n");

      return {
        cleanMarkdown,
        suggestion: {
          action,
          title,
          scopeDescription,
          decisionContent,
          rationale,
          targetTitle,
        },
        hasIncompleteSuggestionBlock: false,
      };
    } catch {
      return {
        cleanMarkdown: sanitizedText,
        suggestion: null,
        hasIncompleteSuggestionBlock: false,
      };
    }
  }

  const incompleteMatch = INCOMPLETE_SOT_FENCE_RE.exec(sanitizedText);
  if (incompleteMatch) {
    return {
      cleanMarkdown: sanitizedText.slice(0, incompleteMatch.index).trimEnd(),
      suggestion: null,
      hasIncompleteSuggestionBlock: true,
    };
  }

  return {
    cleanMarkdown: sanitizedText,
    suggestion: null,
    hasIncompleteSuggestionBlock: false,
  };
}

export function findMatchingActiveSot(
  decisions: SotDecisionView[],
  suggestion: SotSuggestionDraft,
): SotDecisionView | null {
  const active = decisions.filter((d) => d.status === "ACTIVE");
  if (active.length === 0) return null;

  const targetTitle = suggestion.targetTitle?.trim().toLowerCase();
  if (targetTitle) {
    const exact = active.filter(
      (d) => d.title.trim().toLowerCase() === targetTitle,
    );
    if (exact.length === 1) return exact[0];

    const partial = active.filter((d) =>
      d.title.trim().toLowerCase().includes(targetTitle),
    );
    if (partial.length === 1) return partial[0];
    return null;
  }

  if (suggestion.action === "SUPERSEDE") {
    const titleLower = suggestion.title.trim().toLowerCase();
    const exactByTitle = active.filter(
      (d) => d.title.trim().toLowerCase() === titleLower,
    );
    if (exactByTitle.length === 1) return exactByTitle[0];

    const scopeLower = suggestion.scopeDescription.trim().toLowerCase();
    if (scopeLower) {
      const byScope = active.filter(
        (d) => d.scopeDescription.trim().toLowerCase() === scopeLower,
      );
      if (byScope.length === 1) return byScope[0];
    }
  }

  return null;
}

export interface FallbackSotTurnInput {
  sequenceNo: number;
  userContentBlocks: ReadonlyArray<
    | { type: "TEXT"; text: string }
    | { type: "QUOTE_REF"; quoteRefId: string }
  >;
  assistantText: string;
}

function stripMarkdown(text: string): string {
  return text
    .replace(/```[^\r\n]*\r?\n?/g, "")
    .replace(/```/g, "")
    .replace(/`([^`]+)`/g, "$1")
    .replace(/\*\*([^*]+)\*\*/g, "$1")
    .replace(/__([^_]+)__/g, "$1")
    .replace(/\*([^*\n]+)\*/g, "$1")
    .replace(/^[ \t]*#{1,6}[ \t]+/gm, "")
    .replace(/^[ \t]*(?:[-*]|\d+\.)[ \t]+/gm, "")
    .replace(/\n{3,}/g, "\n\n")
    .trim();
}

function truncateAtWord(text: string, maxLen: number): string {
  const clean = text.trim();
  if (clean.length <= maxLen) return clean;
  const sliced = clean.slice(0, maxLen).trimEnd();
  const lastSpace = sliced.lastIndexOf(" ");
  const base =
    lastSpace > Math.floor(maxLen * 0.5) ? sliced.slice(0, lastSpace) : sliced;
  return `${base}...`;
}

export function buildFallbackSotDraftFromTurn(
  turn: FallbackSotTurnInput,
  scopeHint?: string | null,
): Omit<SotSuggestionDraft, "action" | "targetTitle"> {
  const userText = turn.userContentBlocks
    .filter((block): block is { type: "TEXT"; text: string } => block.type === "TEXT")
    .map((block) => block.text.trim())
    .filter(Boolean)
    .join("\n");

  const assistantClean = stripMarkdown(
    parseSotSuggestionFromReply(turn.assistantText).cleanMarkdown,
  );
  const userLines = userText
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter(Boolean);
  const assistantParagraphs = assistantClean
    .split(/\r?\n\s*\r?\n/)
    .map((para) => para.trim())
    .filter(Boolean);

  let title = "";
  if (userLines[0] && userLines[0].length >= 6 && !userLines[0].endsWith("?")) {
    title = truncateAtWord(userLines[0], 90);
  } else if (assistantParagraphs[0]) {
    const firstSentence =
      assistantParagraphs[0].split(/(?:[.!?]\s+|\r?\n)/)[0]?.trim() ||
      assistantParagraphs[0];
    title = truncateAtWord(firstSentence, 90);
  } else {
    title = `Quyết định từ Turn #${turn.sequenceNo}`;
  }

  const scopeDescription = scopeHint?.trim() || "Toàn dự án";

  const assistantSnippet = assistantParagraphs.slice(0, 2).join("\n\n");
  const decisionContent = assistantSnippet
    ? truncateAtWord(assistantSnippet, 600)
    : userText
      ? truncateAtWord(userText, 600)
      : `Quyết định được ghi nhận tại Turn #${turn.sequenceNo}.`;

  const rationale = userText
    ? `Chốt theo trao đổi tại Turn #${turn.sequenceNo}: "${truncateAtWord(userText.replace(/\s+/g, " "), 180)}"`
    : `Chốt từ nội dung trao đổi tại Turn #${turn.sequenceNo}.`;

  return {
    title,
    scopeDescription,
    decisionContent,
    rationale,
  };
}
