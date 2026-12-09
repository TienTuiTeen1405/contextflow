"use client";

import { useQuery } from "@tanstack/react-query";
import { queryKeys } from "@/lib/api/query-keys";
import { getExport } from "../api/export.api";

export function useExportJob(
  userId: string,
  projectId: string | undefined,
  jobId: string | undefined,
  open: boolean,
) {
  return useQuery({
    queryKey: queryKeys.exportJob(userId, projectId, jobId ?? ""),
    queryFn: ({ signal }) => getExport(jobId!, signal),
    enabled: Boolean(userId && jobId && open),
    refetchInterval: ({ state }) =>
      !state.error &&
      (state.data?.status === "PENDING" || state.data?.status === "PROCESSING")
        ? 1500
        : false,
  });
}
