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
  projectDeletionPreview: (userId: string, projectId: string) =>
    ["user", userId, "project", projectId, "deletion-preview"] as const,
  deletionSession: (userId: string, projectId: string, sessionId: string) =>
    [
      "user",
      userId,
      "project",
      projectId,
      "deletion-session",
      sessionId,
    ] as const,
  exportJob: (userId: string, projectId: string | undefined, jobId: string) =>
    projectId
      ? (["user", userId, "project", projectId, "export-job", jobId] as const)
      : (["user", userId, "export-job", jobId] as const),
  projectIntelligence: (userId: string, projectId: string) =>
    ["user", userId, "project", projectId, "intelligence"] as const,
  conversations: (
    userId: string,
    projectId: string,
    filter?: Record<string, unknown>,
  ) =>
    [
      "user",
      userId,
      "project",
      projectId,
      "conversations",
      filter ?? {},
    ] as const,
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
    [
      "user",
      userId,
      "project",
      projectId,
      "stage",
      stageId,
      "turns",
      filter ?? {},
    ] as const,
  contextIndicator: (
    userId: string,
    projectId: string,
    stageId: string,
    conversationId?: string,
    subBranchId?: string,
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
      subBranchId ?? "main",
    ] as const,
  branchTurns: (
    userId: string,
    projectId: string,
    conversationId: string,
    branchId: string,
  ) =>
    [
      "user",
      userId,
      "project",
      projectId,
      "conversation",
      conversationId,
      "branch",
      branchId,
      "turns",
    ] as const,
  condenseJob: (
    userId: string,
    projectId: string,
    conversationId: string,
    branchId: string,
    jobId: string,
  ) =>
    [
      "user",
      userId,
      "project",
      projectId,
      "conversation",
      conversationId,
      "branch",
      branchId,
      "condense",
      jobId,
    ] as const,
  workspaceJob: (
    userId: string,
    projectId: string,
    conversationId: string,
    jobId: string,
  ) =>
    [
      "user",
      userId,
      "project",
      projectId,
      "conversation",
      conversationId,
      "job",
      jobId,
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
  adminUsers: (userId: string, filter?: Record<string, unknown>) =>
    ["user", userId, "admin", "users", filter ?? {}] as const,
  adminPlatformCredential: (userId: string) =>
    ["user", userId, "admin", "platform-credential"] as const,
  adminKekRotationJob: (userId: string, jobId: string) =>
    ["user", userId, "admin", "kek-rotation-job", jobId] as const,
  adminTaskModels: (userId: string) =>
    ["user", userId, "admin", "task-models"] as const,
  adminSettings: (userId: string) =>
    ["user", userId, "admin", "settings"] as const,
  adminQuotaLimits: (userId: string, filter?: Record<string, unknown>) =>
    ["user", userId, "admin", "quota-limits", filter ?? {}] as const,
  adminJobs: (userId: string, filter?: Record<string, unknown>) =>
    ["user", userId, "admin", "jobs", filter ?? {}] as const,
  adminEmbeddingOutbox: (userId: string, filter?: Record<string, unknown>) =>
    ["user", userId, "admin", "embedding-outbox", filter ?? {}] as const,
  adminTemplates: (userId: string, templateType?: string) =>
    ["user", userId, "admin", "templates", templateType ?? "ALL"] as const,
  adminPromptTemplates: (userId: string, taskType?: string) =>
    ["user", userId, "admin", "prompt-templates", taskType ?? "ALL"] as const,
  templates: (userId: string, templateType?: string) =>
    ["user", userId, "templates", templateType ?? "ALL"] as const,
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
