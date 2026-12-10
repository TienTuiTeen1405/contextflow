"use client";

import { useCallback, useEffect, useState } from "react";

const STORAGE_PREFIX = "contextflow:pinned-turns:";

function readPinnedId(storageKey: string): string | null {
  if (typeof window === "undefined") return null;
  try {
    const raw = window.localStorage.getItem(storageKey);
    if (!raw) return null;
    const parsed: unknown = JSON.parse(raw);
    if (typeof parsed === "string" && parsed.length > 0) {
      return parsed;
    }
    if (
      Array.isArray(parsed) &&
      typeof parsed[0] === "string" &&
      parsed[0].length > 0
    ) {
      return parsed[0];
    }
    return null;
  } catch {
    return null;
  }
}

function writePinnedId(storageKey: string, turnId: string | null): void {
  if (typeof window === "undefined") return;
  try {
    if (!turnId) {
      window.localStorage.removeItem(storageKey);
    } else {
      window.localStorage.setItem(storageKey, JSON.stringify(turnId));
    }
  } catch {
    // Ignore storage quota / privacy mode errors in browser
  }
}

export function usePinnedTurn(scopeKey: string) {
  const storageKey = `${STORAGE_PREFIX}${scopeKey}`;
  const [pinnedTurnId, setPinnedTurnId] = useState<string | null>(() =>
    readPinnedId(storageKey),
  );

  useEffect(() => {
    setPinnedTurnId(readPinnedId(storageKey));
  }, [storageKey]);

  const togglePin = useCallback(
    (turnId: string) => {
      setPinnedTurnId((prev) => {
        const next = prev === turnId ? null : turnId;
        writePinnedId(storageKey, next);
        return next;
      });
    },
    [storageKey],
  );

  const unpin = useCallback(() => {
    setPinnedTurnId((prev) => {
      if (prev === null) return prev;
      writePinnedId(storageKey, null);
      return null;
    });
  }, [storageKey]);

  return {
    pinnedTurnId,
    togglePin,
    unpin,
  };
}
