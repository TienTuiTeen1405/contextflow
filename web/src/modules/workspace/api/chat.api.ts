import { apiRequest } from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";

export type Turn = components["schemas"]["Turn"];
export type Turns = components["schemas"]["Turns"];
export type ContentBlock = components["schemas"]["ContentBlock"];
export type QuoteSaved = components["schemas"]["QuoteSaved"];
export type QuoteInput = components["schemas"]["QuoteInput"];
export type MainReference = components["schemas"]["MainReference"];
export type ChatInput = components["schemas"]["ChatInput"];
export type ChatAccepted = components["schemas"]["ChatAccepted"];
export type RequestStatus = components["schemas"]["RequestStatus"];
export type CancelResult = components["schemas"]["CancelResult"];
export type ContextIndicatorView =
  components["schemas"]["ContextIndicatorView"];
export type EventDegraded = components["schemas"]["EventDegraded"];
export type EventStarted = components["schemas"]["EventStarted"];
export type EventCompleted = components["schemas"]["EventCompleted"];
export type EventFailed = components["schemas"]["EventFailed"];
export type EventCancelled = components["schemas"]["EventCancelled"];
export type PrivacyTier = components["schemas"]["PrivacyTier"];
export type UsageStatus = components["schemas"]["UsageStatus"];

export async function listStageTurns(
  projectId: string,
  stageId: string,
  params?: {
    afterSequence?: number;
    beforeSequence?: number;
    limit?: number;
  },
): Promise<Turns> {
  return apiRequest<Turns>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/stages/${encodeURIComponent(stageId)}/turns`,
    {
      query: params,
    },
  );
}

export async function getContextIndicator(
  projectId: string,
  conversationId: string,
  stageId: string,
  subBranchId?: string,
): Promise<ContextIndicatorView> {
  return apiRequest<ContextIndicatorView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/conversations/${encodeURIComponent(conversationId)}/stages/${encodeURIComponent(stageId)}/context-indicator`,
    {
      query: subBranchId ? { subBranchId } : undefined,
    },
  );
}

export async function createChatRequest(
  input: ChatInput,
  idempotencyKey: string,
): Promise<ChatAccepted> {
  return apiRequest<ChatAccepted>("/api/v1/ai/chat-requests", {
    method: "POST",
    idempotencyKey,
    json: input,
  });
}

export async function getChatRequestStatus(
  requestId: string,
): Promise<RequestStatus> {
  return apiRequest<RequestStatus>(
    `/api/v1/ai/requests/${encodeURIComponent(requestId)}`,
  );
}

export async function cancelChatRequest(
  requestId: string,
): Promise<CancelResult> {
  return apiRequest<CancelResult>(
    `/api/v1/ai/requests/${encodeURIComponent(requestId)}/cancel`,
    {
      method: "POST",
    },
  );
}
