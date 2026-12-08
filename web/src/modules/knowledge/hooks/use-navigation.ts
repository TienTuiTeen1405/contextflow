"use client";

import { useQuery } from "@tanstack/react-query";
import { isApiError } from "@/lib/api/client";
import { queryKeys } from "@/lib/api/query-keys";
import {
  getDualPaneSource,
  listContextBoxItems,
  listMainReferenceCandidates,
  searchProjectWorkspace,
  type ProjectSearchType,
  type QuoteSourceKind,
} from "../api/navigation.api";

export function useContextBoxItems(
  userId: string | undefined,
  projectId: string,
  conversationId?: string,
) {
  return useQuery({
    queryKey: [
      ...queryKeys.contextBox(userId ?? "anonymous", projectId),
      conversationId ?? "all",
    ] as const,
    queryFn: () => listContextBoxItems(projectId, conversationId),
    enabled: Boolean(userId && projectId),
  });
}

export function useProjectSearch(
  userId: string | undefined,
  projectId: string,
  query: string,
  types?: ProjectSearchType[],
  limit = 20,
) {
  const trimmed = query.trim();
  const typeKey = (types ?? []).join(",");

  return useQuery({
    queryKey: [
      ...queryKeys.search(userId ?? "anonymous", projectId, trimmed),
      typeKey,
      limit,
    ] as const,
    queryFn: () =>
      searchProjectWorkspace(projectId, {
        q: trimmed,
        types,
        limit,
      }),
    enabled: Boolean(userId && projectId && trimmed.length > 0),
  });
}

export function useMainReferenceCandidates(
  userId: string | undefined,
  projectId: string,
  conversationId: string | undefined,
) {
  return useQuery({
    queryKey: queryKeys.mainReferenceCandidates(
      userId ?? "anonymous",
      projectId,
      conversationId ?? "none",
    ),
    queryFn: () => listMainReferenceCandidates(projectId, conversationId!),
    enabled: Boolean(userId && projectId && conversationId),
  });
}

export function useDualPaneSource(
  userId: string | undefined,
  projectId: string,
  sourceKind?: QuoteSourceKind,
  sourceId?: string,
) {
  return useQuery({
    queryKey: queryKeys.sourceDetail(
      userId ?? "anonymous",
      projectId,
      sourceKind ?? "none",
      sourceId ?? "none",
    ),
    queryFn: () => getDualPaneSource(projectId, sourceKind!, sourceId!),
    enabled: Boolean(userId && projectId && sourceKind && sourceId),
    retry: (failureCount, error) => {
      if (isApiError(error) && (error.status === 410 || error.status === 404)) {
        return false;
      }
      return failureCount < 1;
    },
  });
}
