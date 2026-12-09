import { apiRequest } from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";
import { conversationPath, type WorkspaceJob } from "./branch.api";

type Schemas = components["schemas"];
export type Chapter = Schemas["ChapterView"];
export type ChapterCreateInput = Schemas["ChapterCreateInput"];
export type ChapterEditInput = Schemas["ChapterEditInput"];

export function chapterApi(
  projectId: string,
  conversationId: string,
  stageId: string,
) {
  const conversation = conversationPath(projectId, conversationId);
  const chapters =
    `${conversation}/stages/${encodeURIComponent(stageId)}/chapters` as const;
  const chapter = (id: string) =>
    `${chapters}/${encodeURIComponent(id)}` as const;

  return {
    create: (json: ChapterCreateInput) =>
      apiRequest<Chapter>(chapters, { method: "POST", json }),
    edit: (id: string, json: ChapterEditInput) =>
      apiRequest<Chapter>(chapter(id), { method: "PATCH", json }),
    detect: (idempotencyKey: string) =>
      apiRequest<Schemas["WorkspaceJobAccepted"]>(`${chapters}/detect-topics`, {
        method: "POST",
        idempotencyKey,
      }),
    generate: (id: string, idempotencyKey: string) =>
      apiRequest<Schemas["WorkspaceJobAccepted"]>(
        `${chapter(id)}/summaries/generate`,
        {
          method: "POST",
          idempotencyKey,
        },
      ),
    approve: (
      id: string,
      summaryId: string,
      json: Schemas["ChapterSummaryApproval"],
    ) =>
      apiRequest<Schemas["ChapterSummaryView"]>(
        `${chapter(id)}/summaries/${encodeURIComponent(summaryId)}/approve`,
        { method: "PUT", json },
      ),
    job: (id: string, signal?: AbortSignal) =>
      apiRequest<WorkspaceJob>(
        `${conversation}/jobs/${encodeURIComponent(id)}`,
        { signal },
      ),
  };
}
