"use client";

import { useQuery } from "@tanstack/react-query";
import { queryKeys } from "@/lib/api/query-keys";
import { getUsageSummary } from "../api/usage.api";

export function useUsageSummary(
  userId: string | undefined,
  periodYm?: string,
) {
  return useQuery({
    queryKey: queryKeys.usageSummary(userId ?? "anonymous", periodYm),
    queryFn: () => getUsageSummary(periodYm),
    enabled: Boolean(userId),
  });
}
