import { apiRequest } from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";

export type ProjectView = components["schemas"]["ProjectView"];
export type ProjectsPage = components["schemas"]["ProjectsPage"];
export type ProjectCreateInput = components["schemas"]["ProjectCreateInput"];
export type ProjectPatchInput = components["schemas"]["ProjectPatchInput"];
export type ProjectWritableStatus =
  components["schemas"]["ProjectWritableStatus"];
export type ProjectIntelligenceView =
  components["schemas"]["ProjectIntelligenceView"];
export type ProjectIntelligenceUpdateInput =
  components["schemas"]["ProjectIntelligenceUpdateInput"];
export type ProjectRuleView = components["schemas"]["ProjectRuleView"];
export type ProjectRuleCreateInput =
  components["schemas"]["ProjectRuleCreateInput"];
export type ProjectRulePatchInput =
  components["schemas"]["ProjectRulePatchInput"];
export type RuleEnforcementLevel =
  components["schemas"]["RuleEnforcementLevel"];
export type SkillView = components["schemas"]["SkillView"];
export type ProjectSkillCreateInput =
  components["schemas"]["ProjectSkillCreateInput"];
export type SkillPatchInput = components["schemas"]["SkillPatchInput"];

export interface ListProjectsParams {
  status?: ProjectWritableStatus;
  page?: number;
  size?: number;
}

export function listProjects(
  params?: ListProjectsParams,
): Promise<ProjectsPage> {
  return apiRequest<ProjectsPage>("/api/v1/projects", {
    query: params
      ? {
          status: params.status,
          page: params.page,
          size: params.size,
        }
      : undefined,
  });
}

export function getProject(projectId: string): Promise<ProjectView> {
  return apiRequest<ProjectView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}`,
  );
}

export function createProject(
  input: ProjectCreateInput,
): Promise<ProjectView> {
  return apiRequest<ProjectView>("/api/v1/projects", {
    method: "POST",
    json: input,
  });
}

export function patchProject(
  projectId: string,
  input: ProjectPatchInput,
): Promise<ProjectView> {
  return apiRequest<ProjectView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}`,
    {
      method: "PATCH",
      json: input,
    },
  );
}

export function getProjectIntelligence(
  projectId: string,
): Promise<ProjectIntelligenceView> {
  return apiRequest<ProjectIntelligenceView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/intelligence`,
  );
}

export function putProjectIntelligence(
  projectId: string,
  input: ProjectIntelligenceUpdateInput,
): Promise<ProjectIntelligenceView> {
  return apiRequest<ProjectIntelligenceView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/intelligence`,
    {
      method: "PUT",
      json: input,
    },
  );
}

export function createProjectRule(
  projectId: string,
  input: ProjectRuleCreateInput,
): Promise<ProjectRuleView> {
  return apiRequest<ProjectRuleView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/rules`,
    {
      method: "POST",
      json: input,
    },
  );
}

export function patchProjectRule(
  projectId: string,
  ruleId: string,
  input: ProjectRulePatchInput,
): Promise<ProjectRuleView> {
  return apiRequest<ProjectRuleView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/rules/${encodeURIComponent(ruleId)}`,
    {
      method: "PATCH",
      json: input,
    },
  );
}

export function deleteProjectRule(
  projectId: string,
  ruleId: string,
): Promise<void> {
  return apiRequest<void>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/rules/${encodeURIComponent(ruleId)}`,
    {
      method: "DELETE",
    },
  );
}

export function createProjectSkill(
  projectId: string,
  input: ProjectSkillCreateInput,
): Promise<SkillView> {
  return apiRequest<SkillView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/skills`,
    {
      method: "POST",
      json: input,
    },
  );
}

export function patchProjectSkill(
  projectId: string,
  skillId: string,
  input: SkillPatchInput,
): Promise<SkillView> {
  return apiRequest<SkillView>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/skills/${encodeURIComponent(skillId)}`,
    {
      method: "PATCH",
      json: input,
    },
  );
}

export function deleteProjectSkill(
  projectId: string,
  skillId: string,
): Promise<void> {
  return apiRequest<void>(
    `/api/v1/projects/${encodeURIComponent(projectId)}/skills/${encodeURIComponent(skillId)}`,
    {
      method: "DELETE",
    },
  );
}
