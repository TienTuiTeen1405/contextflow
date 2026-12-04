"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { hasApiErrorCode } from "@/lib/api/client";
import { clearProjectQueries, queryKeys } from "@/lib/api/query-keys";
import {
  createProjectRule,
  createProjectSkill,
  deleteProjectRule,
  deleteProjectSkill,
  getProjectIntelligence,
  patchProjectRule,
  patchProjectSkill,
  putProjectIntelligence,
  type ProjectIntelligenceUpdateInput,
  type ProjectRuleCreateInput,
  type ProjectRulePatchInput,
  type ProjectSkillCreateInput,
  type SkillPatchInput,
} from "../api/project.api";

export function useProjectIntelligence(userId?: string, projectId?: string) {
  return useQuery({
    queryKey: queryKeys.projectIntelligence(
      userId ?? "anonymous",
      projectId ?? "unknown",
    ),
    queryFn: () => getProjectIntelligence(projectId!),
    enabled: Boolean(userId && projectId),
  });
}

export function useUpdateProjectIntelligence(userId: string, projectId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (input: ProjectIntelligenceUpdateInput) =>
      putProjectIntelligence(projectId, input),
    onSuccess: (updated) => {
      queryClient.setQueryData(
        queryKeys.projectIntelligence(userId, projectId),
        updated,
      );
      void queryClient.invalidateQueries({
        queryKey: queryKeys.project(userId, projectId),
      });
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "projects"],
      });
    },
    onError: (error) => {
      if (hasApiErrorCode(error, "PROJECT_DELETING")) {
        clearProjectQueries(queryClient, userId, projectId);
      }
    },
  });
}

export function useCreateProjectRule(userId: string, projectId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (input: ProjectRuleCreateInput) =>
      createProjectRule(projectId, input),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: queryKeys.projectIntelligence(userId, projectId),
      });
    },
  });
}

export function useUpdateProjectRule(userId: string, projectId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({
      ruleId,
      input,
    }: {
      ruleId: string;
      input: ProjectRulePatchInput;
    }) => patchProjectRule(projectId, ruleId, input),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: queryKeys.projectIntelligence(userId, projectId),
      });
    },
  });
}

export function useDeleteProjectRule(userId: string, projectId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (ruleId: string) => deleteProjectRule(projectId, ruleId),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: queryKeys.projectIntelligence(userId, projectId),
      });
    },
  });
}

export function useCreateProjectSkill(userId: string, projectId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (input: ProjectSkillCreateInput) =>
      createProjectSkill(projectId, input),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: queryKeys.projectIntelligence(userId, projectId),
      });
    },
  });
}

export function useUpdateProjectSkill(userId: string, projectId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({
      skillId,
      input,
    }: {
      skillId: string;
      input: SkillPatchInput;
    }) => patchProjectSkill(projectId, skillId, input),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: queryKeys.projectIntelligence(userId, projectId),
      });
    },
  });
}

export function useDeleteProjectSkill(userId: string, projectId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (skillId: string) => deleteProjectSkill(projectId, skillId),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: queryKeys.projectIntelligence(userId, projectId),
      });
    },
  });
}
