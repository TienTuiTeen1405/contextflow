import { apiRequest } from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";

type Schemas = components["schemas"];
export type DeletionSession = Schemas["DeletionSessionResponse"];
export type DeletionStage = Schemas["DeletionStageItemResponse"];
export type DeletionKnowledgeUnit = Schemas["DeletionKnowledgeUnitInput"];

export function deletionApi(projectId: string) {
  const project = `/api/v1/projects/${encodeURIComponent(projectId)}` as const;
  const session = (id: string) =>
    `${project}/deletion-sessions/${encodeURIComponent(id)}` as const;
  const stage = (id: string, stageId: string) =>
    `${session(id)}/stages/${encodeURIComponent(stageId)}` as const;

  return {
    preview: (signal?: AbortSignal) =>
      apiRequest<Schemas["ProjectDeletionPreviewResponse"]>(
        `${project}/deletion-preview`,
        { signal },
      ),
    deleteProject: (confirmProjectName: string, idempotencyKey: string) =>
      apiRequest<Schemas["DeletionAcceptedResponse"]>(project, {
        method: "DELETE",
        json: { confirmProjectName },
        idempotencyKey,
      }),
    start: (conversationId: string, stageId?: string) => {
      const scope =
        `${project}/conversations/${encodeURIComponent(conversationId)}` as const;
      const path = stageId
        ? (`${scope}/stages/${encodeURIComponent(stageId)}` as const)
        : scope;
      return apiRequest<DeletionSession>(`${path}/deletion-sessions`, {
        method: "POST",
      });
    },
    get: (id: string, signal?: AbortSignal) =>
      apiRequest<DeletionSession>(session(id), { signal }),
    retry: (id: string, stageId: string) =>
      apiRequest<DeletionSession>(`${stage(id, stageId)}/retry`, {
        method: "POST",
      }),
    confirm: (id: string, stageId: string, items: DeletionKnowledgeUnit[]) =>
      apiRequest<DeletionSession>(`${stage(id, stageId)}/confirm-knowledge`, {
        method: "POST",
        json: { items },
      }),
    skip: (id: string, stageId: string) =>
      apiRequest<DeletionSession>(`${stage(id, stageId)}/skip`, {
        method: "POST",
        json: { skipWarningAcknowledged: true },
      }),
    cancel: (id: string) =>
      apiRequest<DeletionSession>(`${session(id)}/cancel`, { method: "POST" }),
    execute: (id: string, idempotencyKey: string) =>
      apiRequest<DeletionSession>(`${session(id)}/execute`, {
        method: "POST",
        idempotencyKey,
      }),
  };
}
