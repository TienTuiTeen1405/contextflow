"use client";

import { useEffect, useState } from "react";

export interface DeletionSessionRef {
  sessionId: string;
  conversationId: string;
  stageId?: string;
}

function readSessions(key: string): DeletionSessionRef[] {
  try {
    const value: unknown = JSON.parse(sessionStorage.getItem(key) ?? "[]");
    return Array.isArray(value)
      ? value.filter(
          (entry): entry is DeletionSessionRef =>
            entry !== null &&
            typeof entry === "object" &&
            typeof entry.sessionId === "string" &&
            typeof entry.conversationId === "string" &&
            (entry.stageId === undefined || typeof entry.stageId === "string"),
        )
      : [];
  } catch {
    return [];
  }
}

export function useDeletionSessions(userId: string, projectId: string) {
  const key = `contextflow:deletion-sessions:${userId}:${projectId}`;
  const [state, setState] = useState<{
    key: string;
    sessions: DeletionSessionRef[];
  }>({ key: "", sessions: [] });
  useEffect(() => {
    setState({ key, sessions: userId ? readSessions(key) : [] });
  }, [key, userId]);
  const sessions = state.key === key ? state.sessions : [];

  function update(next: DeletionSessionRef[]) {
    setState({ key, sessions: next });
    try {
      sessionStorage.setItem(key, JSON.stringify(next));
    } catch {
      // The current workspace can still resume sessions when storage is unavailable.
    }
  }

  return {
    sessions,
    remember(ref: DeletionSessionRef) {
      update([
        ...sessions.filter((entry) => entry.sessionId !== ref.sessionId),
        ref,
      ]);
    },
    forget(sessionId: string) {
      update(sessions.filter((entry) => entry.sessionId !== sessionId));
    },
  };
}
