"use client";

import { useQuery } from "@tanstack/react-query";
import { queryKeys } from "@/lib/api/query-keys";
import { chapterApi } from "../api/chapter.api";

export function useWorkspaceJob(
  userId: string,
  projectId: string,
  conversationId: string,
  stageId: string,
  jobId?: string,
) {
  return useQuery({
    queryKey: queryKeys.workspaceJob(
      userId,
      projectId,
      conversationId,
      jobId ?? "",
    ),
    enabled: Boolean(jobId),
    queryFn: ({ signal }) =>
      chapterApi(projectId, conversationId, stageId).job(jobId!, signal),
    refetchInterval: ({ state }) => {
      const status = state.data?.status;
      return !state.error &&
        (!status || status === "PENDING" || status === "PROCESSING")
        ? 1500
        : false;
    },
  });
}
