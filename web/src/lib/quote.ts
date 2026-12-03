export function normalizeLf(text: string): string {
  return text.replace(/\r\n?/g, "\n");
}

export async function sha256HexLfNormalized(text: string): Promise<string> {
  const bytes = new TextEncoder().encode(normalizeLf(text));
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(new Uint8Array(digest), (byte) =>
    byte.toString(16).padStart(2, "0"),
  ).join("");
}

export interface QuoteSelectionResult {
  snapshotText: string;
  locator: {
    charStart: number;
    charEnd: number;
    prefixAnchor: string;
    suffixAnchor: string;
  };
  contentHashSha256Hex: string;
}

export async function buildQuoteSelection(
  canonicalSourceText: string,
  charStart: number,
  charEnd: number,
  anchorLength = 24,
): Promise<QuoteSelectionResult> {
  const normalizedSource = normalizeLf(canonicalSourceText);
  if (charStart < 0 || charEnd <= charStart || charEnd > normalizedSource.length) {
    throw new RangeError("Vị trí trích dẫn vượt quá phạm vi văn bản nguồn.");
  }

  const snapshotText = normalizedSource.slice(charStart, charEnd);
  const prefixStart = Math.max(0, charStart - anchorLength);
  const suffixEnd = Math.min(normalizedSource.length, charEnd + anchorLength);

  const prefixAnchor = normalizedSource.slice(prefixStart, charStart);
  const suffixAnchor = normalizedSource.slice(charEnd, suffixEnd);
  const contentHashSha256Hex = await sha256HexLfNormalized(snapshotText);

  return {
    snapshotText,
    locator: {
      charStart,
      charEnd,
      prefixAnchor,
      suffixAnchor,
    },
    contentHashSha256Hex,
  };
}
