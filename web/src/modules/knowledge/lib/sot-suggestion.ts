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
  /```sot-suggestion\r?\n([\s\S]*?)\r?\n```\s*$/i;
const INCOMPLETE_SOT_FENCE_RE = /```sot-suggestion[\s\S]*$/i;

function readNonEmptyString(value: unknown): string {
  return typeof value === "string" ? value.trim() : "";
}

export function parseSotSuggestionFromReply(text: string): ParsedSotReply {
  const completeMatch = COMPLETE_SOT_FENCE_RE.exec(text);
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
          cleanMarkdown: text,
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

      const cleanMarkdown = text
        .slice(0, completeMatch.index)
        .trimEnd();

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
        cleanMarkdown: text,
        suggestion: null,
        hasIncompleteSuggestionBlock: false,
      };
    }
  }

  const incompleteMatch = INCOMPLETE_SOT_FENCE_RE.exec(text);
  if (incompleteMatch) {
    return {
      cleanMarkdown: text.slice(0, incompleteMatch.index).trimEnd(),
      suggestion: null,
      hasIncompleteSuggestionBlock: true,
    };
  }

  return {
    cleanMarkdown: text,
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
