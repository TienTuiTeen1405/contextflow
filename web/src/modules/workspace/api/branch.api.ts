import { apiRequest } from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";

type Schemas = components["schemas"];
export type SubBranchOutline = Schemas["SubBranchOutlineItem"] & {
  status?: SubBranch["status"];
};
export type SubBranch = Schemas["SubBranchView"];
export type WorkspaceJob = Schemas["WorkspaceJobView"];
export type RetroactiveSelection = Schemas["RetroactiveSelection"];

export function conversationPath(projectId: string, conversationId: string) {
  return `/api/v1/projects/${encodeURIComponent(projectId)}/conversations/${encodeURIComponent(conversationId)}` as const;
}

export function branchApi(
  projectId: string,
  conversationId: string,
  stageId: string,
) {
  const conversation = conversationPath(projectId, conversationId);
  const stage =
    `${conversation}/stages/${encodeURIComponent(stageId)}` as const;
  const branch = (id: string) =>
    `${conversation}/sub-branches/${encodeURIComponent(id)}` as const;
  const condense = (id: string) => `${branch(id)}/condense` as const;

  return {
    create: (json: Schemas["SubBranchCreateInput"]) =>
      apiRequest<SubBranch>(`${stage}/sub-branches`, { method: "POST", json }),
    patch: (id: string, json: Schemas["ConversationPatchInput"]) =>
      apiRequest<SubBranch>(branch(id), { method: "PATCH", json }),
    remove: (id: string, idempotencyKey: string) =>
      apiRequest<void>(branch(id), { method: "DELETE", idempotencyKey }),
    turns: (id: string, afterSequence: number, signal?: AbortSignal) =>
      apiRequest<Schemas["BranchTurnPage"]>(`${branch(id)}/turns`, {
        query: { afterSequence, limit: 30 },
        signal,
      }),
    removeTurn: (id: string, turnId: string, idempotencyKey: string) =>
      apiRequest<void>(`${branch(id)}/turns/${encodeURIComponent(turnId)}`, {
        method: "DELETE",
        idempotencyKey,
      }),
    merge: (id: string, json: Schemas["TurnSelectionInput"]) =>
      apiRequest<Schemas["SelectionResult"]>(`${branch(id)}/merge-selection`, {
        method: "POST",
        json,
      }),
    startCondense: (
      id: string,
      json: Schemas["CondenseInput"],
      idempotencyKey: string,
    ) =>
      apiRequest<Schemas["WorkspaceJobAccepted"]>(condense(id), {
        method: "POST",
        json,
        idempotencyKey,
      }),
    condenseJob: (id: string, jobId: string, signal?: AbortSignal) =>
      apiRequest<WorkspaceJob>(`${condense(id)}/${encodeURIComponent(jobId)}`, {
        signal,
      }),
    confirmCondense: (
      id: string,
      jobId: string,
      json: Schemas["CondenseConfirmInput"],
    ) =>
      apiRequest<Schemas["KnowledgeItemResult"]>(
        `${condense(id)}/${encodeURIComponent(jobId)}/confirm`,
        {
          method: "POST",
          json,
        },
      ),
    createStage: (
      action: "rollover" | "macro-fork",
      json: Schemas["StageCreateInput"],
    ) =>
      apiRequest<Schemas["StageView"]>(`${stage}/${action}`, {
        method: "POST",
        json,
      }),
    previewRetroactive: (json: Schemas["RetroactivePreviewInput"]) =>
      apiRequest<RetroactiveSelection>(`${stage}/retroactive-branch/preview`, {
        method: "POST",
        json,
      }),
    applyRetroactive: (json: RetroactiveSelection, idempotencyKey: string) =>
      apiRequest<SubBranch>(`${stage}/retroactive-branch`, {
        method: "POST",
        json,
        idempotencyKey,
      }),
  };
}
