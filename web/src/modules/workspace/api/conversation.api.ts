import { apiRequest } from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";

export type ConversationView = components["schemas"]["ConversationView"];
export type ConversationsPage = components["schemas"]["ConversationsPage"];
export type TitleCreateInput = components["schemas"]["TitleCreateInput"];
export type ConversationPatchInput =
  components["schemas"]["ConversationPatchInput"];
export type ConversationOutlineView =
  components["schemas"]["ConversationOutlineView"];
export type StageView = components["schemas"]["StageView"];
export type ProjectWritableStatus =
  components["schemas"]["ProjectWritableStatus"];

export interface ListConversationsParams {
  status?: ProjectWritableStatus;
  page?: number;
  size?: number;
}

export function listConversations(
  projectId: string,
  params?: ListConversationsParams,
): Promise<ConversationsPage> {
  return apiRequest<ConversationsPage>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/conversations`,
    {
      query: params
        ? {
            status: params.status,
            page: params.page,
            size: params.size,
          }
        : undefined,
    },
  );
}

export function createConversation(
  projectId: string,
  input: TitleCreateInput,
): Promise<ConversationView> {
  return apiRequest<ConversationView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/conversations`,
    {
      method: "POST",
      json: input,
    },
  );
}

export function patchConversation(
  projectId: string,
  conversationId: string,
  input: ConversationPatchInput,
): Promise<ConversationView> {
  return apiRequest<ConversationView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/conversations/${encodeURIComponent(conversationId)}`,
    {
      method: "PATCH",
      json: input,
    },
  );
}

export function getConversationOutline(
  projectId: string,
  conversationId: string,
): Promise<ConversationOutlineView> {
  return apiRequest<ConversationOutlineView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/conversations/${encodeURIComponent(conversationId)}/outline`,
  );
}
