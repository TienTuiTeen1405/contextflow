import { apiRequest } from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";

export type IntelligenceTemplateType =
  components["schemas"]["IntelligenceTemplateType"];
export type IntelligenceTemplateView =
  components["schemas"]["IntelligenceTemplateView"];

export function listIntelligenceTemplates(
  templateType?: IntelligenceTemplateType,
): Promise<IntelligenceTemplateView[]> {
  return apiRequest<IntelligenceTemplateView[]>("/api/v1/templates", {
    query: {
      templateType: templateType || undefined,
    },
  });
}
