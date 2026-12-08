import { apiRequest } from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";

export type UsageSummaryView = components["schemas"]["UsageSummaryView"];
export type UsageQuotaView = components["schemas"]["UsageQuotaView"];
export type ProjectUsageSummary = components["schemas"]["ProjectUsageSummary"];
export type TaskTypeUsageSummary =
  components["schemas"]["TaskTypeUsageSummary"];
export type UsageRecordItemView = components["schemas"]["UsageRecordItemView"];

export async function getUsageSummary(
  periodYm?: string,
): Promise<UsageSummaryView> {
  return apiRequest<UsageSummaryView>("/api/v1/me/usage-summary", {
    query: periodYm ? { periodYm } : undefined,
  });
}
