"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { hasApiErrorCode } from "@/lib/api/client";
import { clearProjectQueries, queryKeys } from "@/lib/api/query-keys";
import {
  createConversation,
  getConversationOutline,
  listConversations,
  patchConversation,
  type ConversationPatchInput,
  type ListConversationsParams,
  type TitleCreateInput,
} from "../api/conversation.api";

export function useConversations(
  userId?: string,
  projectId?: string,
  params?: ListConversationsParams,
) {
  const filterKey = params
    ? {
        status: params.status ?? null,
        page: params.page ?? 0,
        size: params.size ?? 50,
      }
    : undefined;

  return useQuery({
    queryKey: queryKeys.conversations(
      userId ?? "anonymous",
      projectId ?? "unknown",
      filterKey,
    ),
    queryFn: () => listConversations(projectId!, params),
    enabled: Boolean(userId && projectId),
  });
}

export function useCreateConversation(userId: string, projectId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (input: TitleCreateInput) =>
      createConversation(projectId, input),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "project", projectId, "conversations"],
      });
    },
    onError: (error) => {
      if (hasApiErrorCode(error, "PROJECT_DELETING")) {
        clearProjectQueries(queryClient, userId, projectId);
      }
    },
  });
}

export function usePatchConversation(userId: string, projectId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({
      conversationId,
      input,
    }: {
      conversationId: string;
      input: ConversationPatchInput;
    }) => patchConversation(projectId, conversationId, input),
    onSuccess: (updated) => {
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "project", projectId, "conversations"],
      });
      void queryClient.invalidateQueries({
        queryKey: queryKeys.outline(userId, projectId, updated.id),
      });
    },
  });
}

export function useConversationOutline(
  userId?: string,
  projectId?: string,
  conversationId?: string,
) {
  return useQuery({
    queryKey: queryKeys.outline(
      userId ?? "anonymous",
      projectId ?? "unknown",
      conversationId ?? "none",
    ),
    queryFn: () => getConversationOutline(projectId!, conversationId!),
    enabled: Boolean(userId && projectId && conversationId),
  });
}
