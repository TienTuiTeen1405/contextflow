import { apiRequest } from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";

export type AdminUserView = components["schemas"]["AdminUserView"];
export type AdminUsersPage = components["schemas"]["AdminUsersPage"];
export type AdminUserPatchInput = components["schemas"]["AdminUserPatchInput"];
export type UserRole = components["schemas"]["UserRole"];
export type UserStatus = components["schemas"]["UserStatus"];

export type AdminPlatformCredentialView =
  components["schemas"]["AdminPlatformCredentialView"];
export type AdminPlatformCredentialUpsertInput =
  components["schemas"]["AdminPlatformCredentialUpsertInput"];
export type AdminPlatformCredentialVerifyInput =
  components["schemas"]["AdminPlatformCredentialVerifyInput"];
export type CredentialVerifyView =
  components["schemas"]["CredentialVerifyView"];
export type DeclaredTier = components["schemas"]["DeclaredTier"];

export type KekRotationJobView = components["schemas"]["KekRotationJobView"];

export type AdminTaskModelView = components["schemas"]["AdminTaskModelView"];
export type AdminTaskModelUpdateInput =
  components["schemas"]["AdminTaskModelUpdateInput"];
export type AdminTaskType = AdminTaskModelView["taskType"];

export type AdminPlatformSettingView =
  components["schemas"]["AdminPlatformSettingView"];
export type AdminPlatformSettingUpdateInput =
  components["schemas"]["AdminPlatformSettingUpdateInput"];
export type AdminSettingKey =
  | "max_input_tokens_soft_cap"
  | "explicit_ref_cap_ratio"
  | "embedding_worker_tpm_limit";

export type QuotaScopeType = components["schemas"]["QuotaScopeType"];
export type AdminQuotaLimitView = components["schemas"]["AdminQuotaLimitView"];
export type AdminQuotaLimitUpsertInput =
  components["schemas"]["AdminQuotaLimitUpsertInput"];

export type AdminAiJobView = components["schemas"]["AdminAiJobView"];
export type AdminAiJobsPage = components["schemas"]["AdminAiJobsPage"];
export type AdminEmbeddingOutboxView =
  components["schemas"]["AdminEmbeddingOutboxView"];
export type AdminEmbeddingOutboxPage =
  components["schemas"]["AdminEmbeddingOutboxPage"];
export type AdminEmbeddingOutboxResumeInput =
  components["schemas"]["AdminEmbeddingOutboxResumeInput"];
export type AdminEmbeddingOutboxResumeView =
  components["schemas"]["AdminEmbeddingOutboxResumeView"];

export type IntelligenceTemplateType =
  components["schemas"]["IntelligenceTemplateType"];
export type IntelligenceTemplateView =
  components["schemas"]["IntelligenceTemplateView"];
export type AdminTemplateCreateInput =
  components["schemas"]["AdminTemplateCreateInput"];
export type AdminTemplatePatchInput =
  components["schemas"]["AdminTemplatePatchInput"];
export type RuleEnforcementLevel =
  components["schemas"]["RuleEnforcementLevel"];

export type PromptTaskType = components["schemas"]["PromptTaskType"];
export type AdminPromptTemplateView =
  components["schemas"]["AdminPromptTemplateView"];
export type AdminPromptTemplateCreateInput =
  components["schemas"]["AdminPromptTemplateCreateInput"];

export interface AdminUsersFilter {
  page?: number;
  size?: number;
  email?: string;
  role?: UserRole | "";
  status?: UserStatus | "";
}

export function listAdminUsers(
  filter: AdminUsersFilter,
): Promise<AdminUsersPage> {
  return apiRequest<AdminUsersPage>("/api/v1/admin/users", {
    query: {
      page: filter.page ?? 0,
      size: filter.size ?? 20,
      email: filter.email?.trim() || undefined,
      role: filter.role || undefined,
      status: filter.status || undefined,
    },
  });
}

export function patchAdminUser(
  userId: string,
  input: AdminUserPatchInput,
): Promise<AdminUserView> {
  return apiRequest<AdminUserView>(
    `/api/v1/admin/users/${encodeURIComponent(userId)}`,
    {
      method: "PATCH",
      json: input,
    },
  );
}

export function getPlatformCredential(): Promise<AdminPlatformCredentialView> {
  return apiRequest<AdminPlatformCredentialView>(
    "/api/v1/admin/platform-credential",
  );
}

export function verifyPlatformCredential(
  input: AdminPlatformCredentialVerifyInput,
): Promise<CredentialVerifyView> {
  return apiRequest<CredentialVerifyView>(
    "/api/v1/admin/platform-credential/verify",
    {
      method: "POST",
      json: input,
    },
  );
}

export function upsertPlatformCredential(
  input: AdminPlatformCredentialUpsertInput,
): Promise<AdminPlatformCredentialView> {
  return apiRequest<AdminPlatformCredentialView>(
    "/api/v1/admin/platform-credential",
    {
      method: "PUT",
      json: input,
    },
  );
}

export function deletePlatformCredential(): Promise<void> {
  return apiRequest<void>("/api/v1/admin/platform-credential", {
    method: "DELETE",
  });
}

export function enqueueKekRotation(): Promise<KekRotationJobView> {
  return apiRequest<KekRotationJobView>("/api/v1/admin/encryption/rotate-kek", {
    method: "POST",
  });
}

export function getKekRotationJob(jobId: string): Promise<KekRotationJobView> {
  return apiRequest<KekRotationJobView>(
    `/api/v1/admin/encryption/rotate-kek/${encodeURIComponent(jobId)}`,
  );
}

export function listTaskModels(): Promise<AdminTaskModelView[]> {
  return apiRequest<AdminTaskModelView[]>("/api/v1/admin/task-models");
}

export function updateTaskModel(
  taskType: AdminTaskType,
  input: AdminTaskModelUpdateInput,
): Promise<AdminTaskModelView> {
  return apiRequest<AdminTaskModelView>(
    `/api/v1/admin/task-models/${encodeURIComponent(taskType)}`,
    {
      method: "PUT",
      json: input,
    },
  );
}

export function listPlatformSettings(): Promise<AdminPlatformSettingView[]> {
  return apiRequest<AdminPlatformSettingView[]>("/api/v1/admin/settings");
}

export function updatePlatformSetting(
  key: AdminSettingKey,
  input: AdminPlatformSettingUpdateInput,
): Promise<AdminPlatformSettingView> {
  return apiRequest<AdminPlatformSettingView>(
    `/api/v1/admin/settings/${encodeURIComponent(key)}`,
    {
      method: "PUT",
      json: input,
    },
  );
}

export interface AdminQuotaFilter {
  scopeType?: QuotaScopeType | "";
  scopeId?: string;
}

export function listQuotaLimits(
  filter?: AdminQuotaFilter,
): Promise<AdminQuotaLimitView[]> {
  return apiRequest<AdminQuotaLimitView[]>("/api/v1/admin/quota-limits", {
    query: {
      scopeType: filter?.scopeType || undefined,
      scopeId: filter?.scopeId?.trim() || undefined,
    },
  });
}

export function upsertQuotaLimit(
  input: AdminQuotaLimitUpsertInput,
): Promise<AdminQuotaLimitView> {
  return apiRequest<AdminQuotaLimitView>("/api/v1/admin/quota-limits", {
    method: "PUT",
    json: input,
  });
}

export function deleteQuotaLimit(id: string): Promise<void> {
  return apiRequest<void>(
    `/api/v1/admin/quota-limits/${encodeURIComponent(id)}`,
    {
      method: "DELETE",
    },
  );
}

export interface AdminJobsFilter {
  page?: number;
  size?: number;
  status?: string;
  jobType?: string;
  projectId?: string;
}

export function listAdminJobs(
  filter: AdminJobsFilter,
): Promise<AdminAiJobsPage> {
  return apiRequest<AdminAiJobsPage>("/api/v1/admin/jobs", {
    query: {
      page: filter.page ?? 0,
      size: filter.size ?? 20,
      status: filter.status || undefined,
      jobType: filter.jobType || undefined,
      projectId: filter.projectId?.trim() || undefined,
    },
  });
}

export interface AdminOutboxFilter {
  page?: number;
  size?: number;
  status?: string;
  projectId?: string;
}

export function listEmbeddingOutbox(
  filter: AdminOutboxFilter,
): Promise<AdminEmbeddingOutboxPage> {
  return apiRequest<AdminEmbeddingOutboxPage>(
    "/api/v1/admin/embedding-outbox",
    {
      query: {
        page: filter.page ?? 0,
        size: filter.size ?? 20,
        status: filter.status || undefined,
        projectId: filter.projectId?.trim() || undefined,
      },
    },
  );
}

export function resumeEmbeddingOutbox(
  input?: AdminEmbeddingOutboxResumeInput,
): Promise<AdminEmbeddingOutboxResumeView> {
  return apiRequest<AdminEmbeddingOutboxResumeView>(
    "/api/v1/admin/embedding-outbox/resume",
    {
      method: "POST",
      json: input ?? {},
    },
  );
}

export function listAdminTemplates(
  templateType?: IntelligenceTemplateType,
): Promise<IntelligenceTemplateView[]> {
  return apiRequest<IntelligenceTemplateView[]>("/api/v1/admin/templates", {
    query: {
      templateType: templateType || undefined,
    },
  });
}

export function createAdminTemplate(
  input: AdminTemplateCreateInput,
): Promise<IntelligenceTemplateView> {
  return apiRequest<IntelligenceTemplateView>("/api/v1/admin/templates", {
    method: "POST",
    json: input,
  });
}

export function patchAdminTemplate(
  id: string,
  input: AdminTemplatePatchInput,
): Promise<IntelligenceTemplateView> {
  return apiRequest<IntelligenceTemplateView>(
    `/api/v1/admin/templates/${encodeURIComponent(id)}`,
    {
      method: "PATCH",
      json: input,
    },
  );
}

export function deleteAdminTemplate(id: string): Promise<void> {
  return apiRequest<void>(`/api/v1/admin/templates/${encodeURIComponent(id)}`, {
    method: "DELETE",
  });
}

export function listAdminPromptTemplates(
  taskType?: PromptTaskType,
): Promise<AdminPromptTemplateView[]> {
  return apiRequest<AdminPromptTemplateView[]>(
    "/api/v1/admin/prompt-templates",
    {
      query: {
        taskType: taskType || undefined,
      },
    },
  );
}

export function createAdminPromptTemplate(
  input: AdminPromptTemplateCreateInput,
): Promise<AdminPromptTemplateView> {
  return apiRequest<AdminPromptTemplateView>("/api/v1/admin/prompt-templates", {
    method: "POST",
    json: input,
  });
}

export function activateAdminPromptTemplate(
  id: string,
): Promise<AdminPromptTemplateView> {
  return apiRequest<AdminPromptTemplateView>(
    `/api/v1/admin/prompt-templates/${encodeURIComponent(id)}/activate`,
    {
      method: "POST",
    },
  );
}
