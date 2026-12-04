import { apiRequest } from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";

export type ContextBoxTargetKind = components["schemas"]["ContextBoxTargetKind"];
export type ContextBoxItemView = components["schemas"]["ContextBoxItemView"];
export type ContextBoxListView = components["schemas"]["ContextBoxListView"];
export type ProjectSearchType = components["schemas"]["ProjectSearchType"];
export type ProjectSearchHitView = components["schemas"]["ProjectSearchHitView"];
export type ProjectSearchView = components["schemas"]["ProjectSearchView"];
export type MainReferenceChapterCandidateView =
  components["schemas"]["MainReferenceChapterCandidateView"];
export type MainReferenceTurnCandidateView =
  components["schemas"]["MainReferenceTurnCandidateView"];
export type MainReferenceStageCandidateView =
  components["schemas"]["MainReferenceStageCandidateView"];
export type MainReferenceCandidatesView =
  components["schemas"]["MainReferenceCandidatesView"];
export type DualPaneSourceView = components["schemas"]["DualPaneSourceView"];
export type QuoteSourceKind = components["schemas"]["QuoteSourceKind"];

export async function listContextBoxItems(
  projectId: string,
  conversationId?: string,
): Promise<ContextBoxListView> {
  return apiRequest<ContextBoxListView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/context-box`,
    {
      query: conversationId ? { conversationId } : undefined,
    },
  );
}

export async function searchProjectWorkspace(
  projectId: string,
  params: {
    q: string;
    types?: ProjectSearchType[];
    limit?: number;
  },
): Promise<ProjectSearchView> {
  return apiRequest<ProjectSearchView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/search`,
    {
      query: {
        q: params.q.trim(),
        types: params.types?.length ? params.types.join(",") : undefined,
        limit: params.limit ?? 20,
      },
    },
  );
}

export async function listMainReferenceCandidates(
  projectId: string,
  conversationId: string,
): Promise<MainReferenceCandidatesView> {
  return apiRequest<MainReferenceCandidatesView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/conversations/${encodeURIComponent(conversationId)}/main-reference-candidates`,
  );
}

export async function getDualPaneSource(
  projectId: string,
  sourceKind: QuoteSourceKind,
  sourceId: string,
): Promise<DualPaneSourceView> {
  return apiRequest<DualPaneSourceView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/sources/${encodeURIComponent(sourceKind)}/${encodeURIComponent(sourceId)}`,
  );
}
