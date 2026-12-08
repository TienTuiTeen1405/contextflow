"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { hasApiErrorCode } from "@/lib/api/client";
import { clearProjectQueries, queryKeys } from "@/lib/api/query-keys";
import {
  createProject,
  getProject,
  listProjects,
  patchProject,
  type ListProjectsParams,
  type ProjectCreateInput,
  type ProjectPatchInput,
} from "../api/project.api";

export function useProjects(userId?: string, params?: ListProjectsParams) {
  const filterKey = params
    ? {
        status: params.status ?? null,
        page: params.page ?? 0,
        size: params.size ?? 20,
      }
    : undefined;

  return useQuery({
    queryKey: queryKeys.projects(userId ?? "anonymous", filterKey),
    queryFn: () => listProjects(params),
    enabled: Boolean(userId),
  });
}

export function useProject(userId?: string, projectId?: string) {
  return useQuery({
    queryKey: queryKeys.project(
      userId ?? "anonymous",
      projectId ?? "unknown",
    ),
    queryFn: () => getProject(projectId!),
    enabled: Boolean(userId && projectId),
  });
}

export function useCreateProject(userId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (input: ProjectCreateInput) => createProject(input),
    onSuccess: (created) => {
      queryClient.setQueryData(queryKeys.project(userId, created.id), created);
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "projects"],
      });
    },
  });
}

export function usePatchProject(userId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({
      projectId,
      input,
    }: {
      projectId: string;
      input: ProjectPatchInput;
    }) => patchProject(projectId, input),
    onSuccess: (updated) => {
      queryClient.setQueryData(queryKeys.project(userId, updated.id), updated);
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "projects"],
      });
    },
    onError: (error, variables) => {
      if (hasApiErrorCode(error, "PROJECT_DELETING")) {
        clearProjectQueries(queryClient, userId, variables.projectId);
      }
    },
  });
}
