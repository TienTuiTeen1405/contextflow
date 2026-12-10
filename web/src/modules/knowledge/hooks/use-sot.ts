"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { createIdempotencyKey } from "@/lib/api/client";
import { queryKeys } from "@/lib/api/query-keys";
import {
  createSotDecision,
  listSotDecisions,
  revokeSotDecision,
  supersedeSotDecision,
  type SotDecisionCreateInput,
} from "../api/sot.api";

export function useSotDecisions(
  userId: string | undefined,
  projectId: string,
  includeHistorical = false,
) {
  return useQuery({
    queryKey: queryKeys.sotDecisions(
      userId ?? "anonymous",
      projectId,
      includeHistorical,
    ),
    queryFn: () => listSotDecisions(projectId, includeHistorical),
    enabled: Boolean(userId && projectId),
  });
}

export function useCreateSotDecision(userId: string, projectId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({
      input,
      idempotencyKey,
    }: {
      input: SotDecisionCreateInput;
      idempotencyKey?: string;
    }) =>
      createSotDecision(
        projectId,
        input,
        idempotencyKey ?? createIdempotencyKey(),
      ),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "project", projectId, "sot-decisions"],
      });
    },
  });
}

export function useSupersedeSotDecision(userId: string, projectId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({
      decisionId,
      input,
      idempotencyKey,
    }: {
      decisionId: string;
      input: SotDecisionCreateInput;
      idempotencyKey?: string;
    }) =>
      supersedeSotDecision(
        projectId,
        decisionId,
        input,
        idempotencyKey ?? createIdempotencyKey(),
      ),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "project", projectId, "sot-decisions"],
      });
    },
  });
}

export function useRevokeSotDecision(userId: string, projectId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({
      decisionId,
      idempotencyKey,
    }: {
      decisionId: string;
      idempotencyKey?: string;
    }) =>
      revokeSotDecision(
        projectId,
        decisionId,
        idempotencyKey ?? createIdempotencyKey(),
      ),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: ["user", userId, "project", projectId, "sot-decisions"],
      });
    },
  });
}
