"use client";

import { useQuery } from "@tanstack/react-query";
import { queryKeys } from "@/lib/api/query-keys";
import { deletionApi } from "../api/deletion.api";

export function useProjectDeletionPreview(userId: string, projectId: string) {
  return useQuery({
    queryKey: queryKeys.projectDeletionPreview(userId, projectId),
    queryFn: ({ signal }) => deletionApi(projectId).preview(signal),
    enabled: Boolean(userId),
  });
}

export function useDeletionSession(
  userId: string,
  projectId: string,
  sessionId?: string,
) {
  return useQuery({
    queryKey: queryKeys.deletionSession(userId, projectId, sessionId ?? ""),
    queryFn: ({ signal }) => deletionApi(projectId).get(sessionId!, signal),
    enabled: Boolean(userId && sessionId),
    refetchInterval: ({ state }) => {
      if (state.error) return false;
      return state.data?.status === "EXECUTING" ||
        state.data?.stages.some(
          ({ stageStatus }) =>
            stageStatus === "PENDING" || stageStatus === "PROCESSING",
        )
        ? 1500
        : false;
    },
  });
}
