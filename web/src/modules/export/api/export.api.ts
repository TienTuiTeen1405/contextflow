import { apiRequest, apiResponse } from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";

type Schemas = components["schemas"];
export type ExportJob = Schemas["ExportJobView"];
export type ExportFormat = Schemas["ExportFormat"];
export type ExportTarget =
  | { exportScope: "PERSONAL_INTELLIGENCE" }
  | {
      exportScope: "PROJECT_ARCHIVE" | "PROJECT_CONFIGURATION";
      projectId: string;
    }
  | { exportScope: "CONVERSATION"; projectId: string; conversationId: string };

const exportPath = (jobId: string) =>
  `/api/v1/exports/${encodeURIComponent(jobId)}` as const;

export function createExport(
  target: ExportTarget,
  exportFormat: ExportFormat,
  idempotencyKey: string,
) {
  const json: Schemas["ExportCreateInput"] = { ...target, exportFormat };
  return apiRequest<ExportJob>("/api/v1/exports", {
    method: "POST",
    json,
    idempotencyKey,
  });
}

export function getExport(jobId: string, signal?: AbortSignal) {
  return apiRequest<ExportJob>(exportPath(jobId), { signal });
}

export async function downloadExport(job: ExportJob) {
  const response = await apiResponse(`${exportPath(job.id)}/download`, {
    headers: {
      Accept: "application/json, text/markdown, application/octet-stream",
    },
  });
  const url = URL.createObjectURL(await response.blob());
  const link = document.createElement("a");
  link.href = url;
  link.download = job.fileName;
  document.body.append(link);
  link.click();
  link.remove();
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}
