"use client";

import { useQuery } from "@tanstack/react-query";
import { queryKeys } from "@/lib/api/query-keys";
import { getContextIndicator, listStageTurns } from "../api/chat.api";

export function useStageTurns(
  userId: string | undefined,
  projectId: string,
  stageId: string | undefined,
  params?: {
    afterSequence?: number;
    beforeSequence?: number;
    limit?: number;
  },
) {
  return useQuery({
    queryKey: queryKeys.turns(
      userId ?? "anonymous",
      projectId,
      stageId ?? "none",
      params ?? {},
    ),
    queryFn: () => listStageTurns(projectId, stageId!, params),
    enabled: Boolean(userId && projectId && stageId),
  });
}

export function useContextIndicator(
  userId: string | undefined,
  projectId: string,
  conversationId: string | undefined,
  stageId: string | undefined,
  subBranchId?: string,
) {
  return useQuery({
    queryKey: queryKeys.contextIndicator(
      userId ?? "anonymous",
      projectId,
      stageId ?? "none",
      conversationId,
      subBranchId,
    ),
    queryFn: () =>
      getContextIndicator(projectId, conversationId!, stageId!, subBranchId),
    enabled: Boolean(userId && projectId && conversationId && stageId),
  });
}
