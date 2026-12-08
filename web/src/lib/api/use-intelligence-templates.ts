"use client";

import { useQuery } from "@tanstack/react-query";
import { queryKeys } from "@/lib/api/query-keys";
import {
  listIntelligenceTemplates,
  type IntelligenceTemplateType,
} from "./templates.api";

export function useIntelligenceTemplates(
  userId: string | undefined,
  templateType?: IntelligenceTemplateType,
) {
  return useQuery({
    queryKey: queryKeys.templates(userId ?? "", templateType),
    queryFn: () => listIntelligenceTemplates(templateType),
    enabled: Boolean(userId),
  });
}
