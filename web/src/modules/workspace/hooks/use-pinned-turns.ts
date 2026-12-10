"use client";

import { useCallback, useEffect, useMemo, useState } from "react";

const STORAGE_PREFIX = "contextflow:pinned-turns:";

function readPinnedIds(storageKey: string): string[] {
  if (typeof window === "undefined") return [];
  try {
    const raw = window.localStorage.getItem(storageKey);
    if (!raw) return [];
    const parsed: unknown = JSON.parse(raw);
    if (!Array.isArray(parsed)) return [];
    const seen = new Set<string>();
    const result: string[] = [];
    for (const item of parsed) {
      if (typeof item === "string" && item.length > 0 && !seen.has(item)) {
        seen.add(item);
        result.push(item);
      }
    }
    return result;
  } catch {
    return [];
  }
}

function writePinnedIds(storageKey: string, ids: string[]): void {
  if (typeof window === "undefined") return;
  try {
    if (ids.length === 0) {
      window.localStorage.removeItem(storageKey);
    } else {
      window.localStorage.setItem(storageKey, JSON.stringify(ids));
    }
  } catch {
    // Ignore storage quota / privacy mode errors in browser
  }
}

export function usePinnedTurns(scopeKey: string) {
  const storageKey = `${STORAGE_PREFIX}${scopeKey}`;
  const [pinnedTurnIds, setPinnedTurnIds] = useState<string[]>(() =>
    readPinnedIds(storageKey),
  );

  useEffect(() => {
    setPinnedTurnIds(readPinnedIds(storageKey));
  }, [storageKey]);

  const pinnedSet = useMemo<ReadonlySet<string>>(
    () => new Set(pinnedTurnIds),
    [pinnedTurnIds],
  );

  const togglePin = useCallback(
    (turnId: string) => {
      setPinnedTurnIds((prev) => {
        const next = prev.includes(turnId)
          ? prev.filter((id) => id !== turnId)
          : [turnId, ...prev.filter((id) => id !== turnId)];
        writePinnedIds(storageKey, next);
        return next;
      });
    },
    [storageKey],
  );

  const unpin = useCallback(
    (turnId: string) => {
      setPinnedTurnIds((prev) => {
        if (!prev.includes(turnId)) return prev;
        const next = prev.filter((id) => id !== turnId);
        writePinnedIds(storageKey, next);
        return next;
      });
    },
    [storageKey],
  );

  return {
    pinnedTurnIds,
    pinnedSet,
    togglePin,
    unpin,
  };
}
