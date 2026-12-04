"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { createIdempotencyKey } from "@/lib/api/client";
import { queryKeys } from "@/lib/api/query-keys";
import {
  deleteKnowledgeItem,
  getKnowledgeItem,
  listKnowledgeItems,
  promoteQuote,
  type KnowledgeItemType,
  type PromoteQuoteInput,
} from "../api/knowledge.api";

export function useKnowledgeItems(
  userId: string | undefined,
  projectId: string,
  filter?: {
    itemType?: KnowledgeItemType;
    query?: string;
  },
) {
  return useQuery({
    queryKey: queryKeys.knowledgeItems(
      userId ?? "anonymous",
      projectId,
      filter ?? {},
    ),
    queryFn: () => listKnowledgeItems(projectId, filter),
    enabled: Boolean(userId && projectId),
  });
}

export function useKnowledgeItemDetail(
  userId: string | undefined,
  projectId: string,
  itemId: string | null,
) {
  return useQuery({
    queryKey: queryKeys.knowledgeItem(
      userId ?? "anonymous",
      projectId,
      itemId ?? "none",
    ),
    queryFn: () => getKnowledgeItem(projectId, itemId!),
    enabled: Boolean(userId && projectId && itemId),
  });
}

export function useDeleteKnowledgeItem(userId: string, projectId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (itemId: string) => deleteKnowledgeItem(projectId, itemId),
    onSuccess: (_void, itemId) => {
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "project", projectId, "knowledge-items"],
      });
      queryClient.removeQueries({
        queryKey: queryKeys.knowledgeItem(userId, projectId, itemId),
      });
      void queryClient.invalidateQueries({
        queryKey: queryKeys.contextBox(userId, projectId),
      });
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "project", projectId, "sot-decisions"],
      });
    },
  });
}

export function usePromoteQuote(userId: string, projectId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({
      quoteRefId,
      input,
      idempotencyKey,
    }: {
      quoteRefId: string;
      input: PromoteQuoteInput;
      idempotencyKey?: string;
    }) =>
      promoteQuote(
        projectId,
        quoteRefId,
        input,
        idempotencyKey ?? createIdempotencyKey(),
      ),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "project", projectId, "knowledge-items"],
      });
    },
  });
}
