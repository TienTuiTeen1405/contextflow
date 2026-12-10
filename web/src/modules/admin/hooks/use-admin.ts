"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { queryKeys } from "@/lib/api/query-keys";
import {
  activateAdminPromptTemplate,
  createAdminPromptTemplate,
  createAdminTemplate,
  deleteAdminTemplate,
  deletePlatformCredential,
  deleteQuotaLimit,
  enqueueKekRotation,
  getKekRotationJob,
  getPlatformCredential,
  listAdminJobs,
  listAdminPromptTemplates,
  listAdminTemplates,
  listAdminUsers,
  listEmbeddingOutbox,
  listPlatformSettings,
  listQuotaLimits,
  listTaskModels,
  patchAdminTemplate,
  patchAdminUser,
  resumeEmbeddingOutbox,
  updatePlatformSetting,
  updateTaskModel,
  upsertPlatformCredential,
  upsertQuotaLimit,
  verifyPlatformCredential,
  type AdminEmbeddingOutboxResumeInput,
  type AdminJobsFilter,
  type AdminOutboxFilter,
  type AdminPlatformCredentialUpsertInput,
  type AdminPlatformCredentialVerifyInput,
  type AdminPlatformSettingUpdateInput,
  type AdminPromptTemplateCreateInput,
  type AdminQuotaFilter,
  type AdminQuotaLimitUpsertInput,
  type AdminSettingKey,
  type AdminTaskModelUpdateInput,
  type AdminTaskType,
  type AdminTemplateCreateInput,
  type AdminTemplatePatchInput,
  type AdminUserPatchInput,
  type AdminUsersFilter,
  type IntelligenceTemplateType,
  type PromptTaskType,
} from "../api/admin.api";

export function useAdminUsers(
  userId: string | undefined,
  filter: AdminUsersFilter,
) {
  return useQuery({
    queryKey: queryKeys.adminUsers(userId ?? "", { ...filter }),
    queryFn: () => listAdminUsers(filter),
    enabled: Boolean(userId),
  });
}

export function usePatchAdminUser(userId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({
      targetUserId,
      input,
    }: {
      targetUserId: string;
      input: AdminUserPatchInput;
    }) => patchAdminUser(targetUserId, input),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "admin", "users"],
      });
    },
  });
}

export function useAdminPlatformCredential(userId: string | undefined) {
  return useQuery({
    queryKey: queryKeys.adminPlatformCredential(userId ?? ""),
    queryFn: () => getPlatformCredential(),
    enabled: Boolean(userId),
  });
}

export function useVerifyPlatformCredential() {
  return useMutation({
    mutationFn: (input: AdminPlatformCredentialVerifyInput) =>
      verifyPlatformCredential(input),
  });
}

export function useUpsertPlatformCredential(userId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (input: AdminPlatformCredentialUpsertInput) =>
      upsertPlatformCredential(input),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: queryKeys.adminPlatformCredential(userId),
      });
    },
  });
}

export function useDeletePlatformCredential(userId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => deletePlatformCredential(),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: queryKeys.adminPlatformCredential(userId),
      });
    },
  });
}

export function useEnqueueKekRotation(userId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => enqueueKekRotation(),
    onSuccess: (job) => {
      queryClient.setQueryData(
        queryKeys.adminKekRotationJob(userId, job.jobId),
        job,
      );
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "admin", "jobs"],
      });
    },
  });
}

export function useKekRotationJob(
  userId: string | undefined,
  jobId: string | null,
) {
  return useQuery({
    queryKey: queryKeys.adminKekRotationJob(userId ?? "", jobId ?? ""),
    queryFn: () => getKekRotationJob(jobId ?? ""),
    enabled: Boolean(userId && jobId),
    refetchInterval: (query) => {
      const status = query.state.data?.status;
      return status === "PENDING" || status === "PROCESSING" ? 1500 : false;
    },
  });
}

export function useAdminTaskModels(userId: string | undefined) {
  return useQuery({
    queryKey: queryKeys.adminTaskModels(userId ?? ""),
    queryFn: () => listTaskModels(),
    enabled: Boolean(userId),
  });
}

export function useUpdateAdminTaskModel(userId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({
      taskType,
      input,
    }: {
      taskType: AdminTaskType;
      input: AdminTaskModelUpdateInput;
    }) => updateTaskModel(taskType, input),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: queryKeys.adminTaskModels(userId),
      });
    },
  });
}

export function useAdminPlatformSettings(userId: string | undefined) {
  return useQuery({
    queryKey: queryKeys.adminSettings(userId ?? ""),
    queryFn: () => listPlatformSettings(),
    enabled: Boolean(userId),
  });
}

export function useUpdateAdminPlatformSetting(userId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({
      key,
      input,
    }: {
      key: AdminSettingKey;
      input: AdminPlatformSettingUpdateInput;
    }) => updatePlatformSetting(key, input),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: queryKeys.adminSettings(userId),
      });
    },
  });
}

export function useAdminQuotaLimits(
  userId: string | undefined,
  filter?: AdminQuotaFilter,
) {
  return useQuery({
    queryKey: queryKeys.adminQuotaLimits(userId ?? "", { ...filter }),
    queryFn: () => listQuotaLimits(filter),
    enabled: Boolean(userId),
  });
}

export function useUpsertAdminQuotaLimit(userId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (input: AdminQuotaLimitUpsertInput) => upsertQuotaLimit(input),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "admin", "quota-limits"],
      });
    },
  });
}

export function useDeleteAdminQuotaLimit(userId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => deleteQuotaLimit(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "admin", "quota-limits"],
      });
    },
  });
}

export function useAdminJobs(
  userId: string | undefined,
  filter: AdminJobsFilter,
) {
  return useQuery({
    queryKey: queryKeys.adminJobs(userId ?? "", { ...filter }),
    queryFn: () => listAdminJobs(filter),
    enabled: Boolean(userId),
  });
}

export function useAdminEmbeddingOutbox(
  userId: string | undefined,
  filter: AdminOutboxFilter,
) {
  return useQuery({
    queryKey: queryKeys.adminEmbeddingOutbox(userId ?? "", { ...filter }),
    queryFn: () => listEmbeddingOutbox(filter),
    enabled: Boolean(userId),
  });
}

export function useResumeEmbeddingOutbox(userId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (input?: AdminEmbeddingOutboxResumeInput) =>
      resumeEmbeddingOutbox(input),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "admin", "embedding-outbox"],
      });
    },
  });
}

export function useAdminTemplates(
  userId: string | undefined,
  templateType?: IntelligenceTemplateType,
) {
  return useQuery({
    queryKey: queryKeys.adminTemplates(userId ?? "", templateType),
    queryFn: () => listAdminTemplates(templateType),
    enabled: Boolean(userId),
  });
}

export function useCreateAdminTemplate(userId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (input: AdminTemplateCreateInput) => createAdminTemplate(input),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "admin", "templates"],
      });
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "templates"],
      });
    },
  });
}

export function usePatchAdminTemplate(userId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({
      id,
      input,
    }: {
      id: string;
      input: AdminTemplatePatchInput;
    }) => patchAdminTemplate(id, input),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "admin", "templates"],
      });
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "templates"],
      });
    },
  });
}

export function useDeleteAdminTemplate(userId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => deleteAdminTemplate(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "admin", "templates"],
      });
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "templates"],
      });
    },
  });
}

export function useAdminPromptTemplates(
  userId: string | undefined,
  taskType?: PromptTaskType,
) {
  return useQuery({
    queryKey: queryKeys.adminPromptTemplates(userId ?? "", taskType),
    queryFn: () => listAdminPromptTemplates(taskType),
    enabled: Boolean(userId),
  });
}

export function useCreateAdminPromptTemplate(userId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (input: AdminPromptTemplateCreateInput) =>
      createAdminPromptTemplate(input),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "admin", "prompt-templates"],
      });
    },
  });
}

export function useActivateAdminPromptTemplate(userId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => activateAdminPromptTemplate(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "admin", "prompt-templates"],
      });
    },
  });
}
