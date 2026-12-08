import { apiRequest } from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";

export type SotDecisionStatus = components["schemas"]["SotDecisionStatus"];
export type SotEvidenceKind = components["schemas"]["SotEvidenceKind"];
export type SotEvidenceStatus = components["schemas"]["SotEvidenceStatus"];
export type SotDecisionEvidenceInput =
  components["schemas"]["SotDecisionEvidenceInput"];
export type SotDecisionEvidenceView =
  components["schemas"]["SotDecisionEvidenceView"];
export type SotDecisionCreateInput =
  components["schemas"]["SotDecisionCreateInput"];
export type SotDecisionView = components["schemas"]["SotDecisionView"];
export type SotDecisionListView =
  components["schemas"]["SotDecisionListView"];

export async function listSotDecisions(
  projectId: string,
  includeHistorical = false,
): Promise<SotDecisionListView> {
  return apiRequest<SotDecisionListView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/sot-decisions`,
    {
      query: { includeHistorical },
    },
  );
}

export async function createSotDecision(
  projectId: string,
  input: SotDecisionCreateInput,
  idempotencyKey: string,
): Promise<SotDecisionView> {
  return apiRequest<SotDecisionView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/sot-decisions`,
    {
      method: "POST",
      idempotencyKey,
      json: input,
    },
  );
}

export async function supersedeSotDecision(
  projectId: string,
  decisionId: string,
  input: SotDecisionCreateInput,
  idempotencyKey: string,
): Promise<SotDecisionView> {
  return apiRequest<SotDecisionView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/sot-decisions/${encodeURIComponent(decisionId)}/supersede`,
    {
      method: "POST",
      idempotencyKey,
      json: input,
    },
  );
}

export async function revokeSotDecision(
  projectId: string,
  decisionId: string,
  idempotencyKey: string,
): Promise<SotDecisionView> {
  return apiRequest<SotDecisionView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/sot-decisions/${encodeURIComponent(decisionId)}/revoke`,
    {
      method: "POST",
      idempotencyKey,
    },
  );
}
