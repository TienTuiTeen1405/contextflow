import type { QueryClient } from "@tanstack/react-query";

export const queryKeys = {
  me: () => ["me"] as const,
  personalIntelligence: (userId: string) =>
    ["user", userId, "personal-intelligence"] as const,
  credential: (userId: string) => ["user", userId, "credential"] as const,
  usageSummary: (userId: string, periodYm?: string) =>
    ["user", userId, "usage-summary", periodYm ?? "current"] as const,
  projects: (userId: string, filter?: Record<string, unknown>) =>
    ["user", userId, "projects", filter ?? {}] as const,
  project: (userId: string, projectId: string) =>
    ["user", userId, "project", projectId] as const,
  projectIntelligence: (userId: string, projectId: string) =>
    ["user", userId, "project", projectId, "intelligence"] as const,
  conversations: (
    userId: string,
    projectId: string,
    filter?: Record<string, unknown>,
  ) => ["user", userId, "project", projectId, "conversations", filter ?? {}] as const,
  outline: (userId: string, projectId: string, conversationId: string) =>
    [
      "user",
      userId,
      "project",
      projectId,
      "conversation",
      conversationId,
      "outline",
    ] as const,
  turns: (
    userId: string,
    projectId: string,
    stageId: string,
    filter?: Record<string, unknown>,
  ) =>
    ["user", userId, "project", projectId, "stage", stageId, "turns", filter ?? {}] as const,
  contextIndicator: (
    userId: string,
    projectId: string,
    stageId: string,
    conversationId?: string,
  ) =>
    [
      "user",
      userId,
      "project",
      projectId,
      "stage",
      stageId,
      "context-indicator",
      conversationId ?? "default",
    ] as const,
  sotDecisions: (
    userId: string,
    projectId: string,
    includeHistorical?: boolean,
  ) =>
    [
      "user",
      userId,
      "project",
      projectId,
      "sot-decisions",
      Boolean(includeHistorical),
    ] as const,
  knowledgeItems: (
    userId: string,
    projectId: string,
    filter?: Record<string, unknown>,
  ) =>
    [
      "user",
      userId,
      "project",
      projectId,
      "knowledge-items",
      filter ?? {},
    ] as const,
  knowledgeItem: (userId: string, projectId: string, itemId: string) =>
    ["user", userId, "project", projectId, "knowledge-item", itemId] as const,
  contextBox: (userId: string, projectId: string) =>
    ["user", userId, "project", projectId, "context-box"] as const,
  search: (userId: string, projectId: string, query: string) =>
    ["user", userId, "project", projectId, "search", query] as const,
  mainReferenceCandidates: (
    userId: string,
    projectId: string,
    conversationId: string,
  ) =>
    [
      "user",
      userId,
      "project",
      projectId,
      "conversation",
      conversationId,
      "main-reference-candidates",
    ] as const,
  sourceDetail: (
    userId: string,
    projectId: string,
    sourceKind: string,
    sourceId: string,
  ) =>
    [
      "user",
      userId,
      "project",
      projectId,
      "source",
      sourceKind,
      sourceId,
    ] as const,
};

export function clearUserQueries(queryClient: QueryClient): void {
  queryClient.clear();
}

export function clearProjectQueries(
  queryClient: QueryClient,
  userId: string,
  projectId: string,
): void {
  queryClient.removeQueries({
    queryKey: ["user", userId, "project", projectId],
  });
}
