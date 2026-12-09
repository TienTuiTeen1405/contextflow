"use client";

import { useInfiniteQuery, useQuery } from "@tanstack/react-query";
import { queryKeys } from "@/lib/api/query-keys";
import { branchApi } from "../api/branch.api";

export function useBranchTurns(
  userId: string,
  projectId: string,
  conversationId: string,
  stageId: string,
  branchId?: string,
) {
  return useInfiniteQuery({
    queryKey: queryKeys.branchTurns(
      userId,
      projectId,
      conversationId,
      branchId ?? "",
    ),
    enabled: Boolean(userId && branchId),
    initialPageParam: 0,
    queryFn: ({ pageParam, signal }) =>
      branchApi(projectId, conversationId, stageId).turns(
        branchId!,
        pageParam,
        signal,
      ),
    getNextPageParam: (last) =>
      last.hasMore ? last.nextAfterSequence : undefined,
  });
}

export function useCondenseJob(
  userId: string,
  projectId: string,
  conversationId: string,
  stageId: string,
  branchId: string,
  jobId?: string,
) {
  return useQuery({
    queryKey: queryKeys.condenseJob(
      userId,
      projectId,
      conversationId,
      branchId,
      jobId ?? "",
    ),
    enabled: Boolean(jobId),
    queryFn: ({ signal }) =>
      branchApi(projectId, conversationId, stageId).condenseJob(
        branchId,
        jobId!,
        signal,
      ),
    refetchInterval: ({ state }) => {
      const status = state.data?.status;
      return !state.error &&
        (!status || status === "PENDING" || status === "PROCESSING")
        ? 1500
        : false;
    },
  });
}
