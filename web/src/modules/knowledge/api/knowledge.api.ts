import { apiRequest } from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";

export type KnowledgeItemType = components["schemas"]["KnowledgeItemType"];
export type KnowledgeSourceLinkStatus =
  components["schemas"]["KnowledgeSourceLinkStatus"];
export type KnowledgeEmbeddingStatus =
  components["schemas"]["KnowledgeEmbeddingStatus"];
export type KnowledgeEmbeddingSummaryView =
  components["schemas"]["KnowledgeEmbeddingSummaryView"];
export type KnowledgeItemView = components["schemas"]["KnowledgeItemView"];
export type KnowledgeItemDetailView =
  components["schemas"]["KnowledgeItemDetailView"];
export type KnowledgeItemListView =
  components["schemas"]["KnowledgeItemListView"];
export type PromoteQuoteInput = components["schemas"]["PromoteQuoteInput"];

export async function listKnowledgeItems(
  projectId: string,
  params?: {
    itemType?: KnowledgeItemType;
    query?: string;
  },
): Promise<KnowledgeItemListView> {
  return apiRequest<KnowledgeItemListView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/knowledge-items`,
    {
      query: {
        itemType: params?.itemType,
        query: params?.query?.trim() || undefined,
      },
    },
  );
}

export async function getKnowledgeItem(
  projectId: string,
  itemId: string,
): Promise<KnowledgeItemDetailView> {
  return apiRequest<KnowledgeItemDetailView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/knowledge-items/${encodeURIComponent(itemId)}`,
  );
}

export async function deleteKnowledgeItem(
  projectId: string,
  itemId: string,
): Promise<void> {
  return apiRequest<void>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/knowledge-items/${encodeURIComponent(itemId)}`,
    {
      method: "DELETE",
    },
  );
}

export async function promoteQuote(
  projectId: string,
  quoteRefId: string,
  input: PromoteQuoteInput,
  idempotencyKey: string,
): Promise<KnowledgeItemDetailView> {
  return apiRequest<KnowledgeItemDetailView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/quotes/${encodeURIComponent(quoteRefId)}/promote`,
    {
      method: "POST",
      idempotencyKey,
      json: input,
    },
  );
}
