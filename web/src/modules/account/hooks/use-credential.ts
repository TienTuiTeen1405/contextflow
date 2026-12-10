"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { queryKeys } from "@/lib/api/query-keys";
import {
  acknowledgePrivacy,
  deleteCredential,
  getCredentialStatus,
  upsertCredential,
  verifyCredential,
  type CredentialUpsertInput,
  type CredentialVerifyInput,
  type PrivacyAcknowledgementInput,
} from "../api/credential.api";

export function useCredentialStatus(userId?: string) {
  return useQuery({
    queryKey: queryKeys.credential(userId ?? "anonymous"),
    queryFn: () => getCredentialStatus(),
    enabled: Boolean(userId),
  });
}

export function useVerifyCredential() {
  return useMutation({
    mutationFn: (input: CredentialVerifyInput) => verifyCredential(input),
  });
}

export function useUpsertCredential(userId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (input: CredentialUpsertInput) => upsertCredential(input),
    onSuccess: (updated) => {
      queryClient.setQueryData(queryKeys.credential(userId), updated);
    },
  });
}

export function useDeleteCredential(userId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: () => deleteCredential(),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: queryKeys.credential(userId),
      });
    },
  });
}

export function useAcknowledgePrivacy(userId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (input: PrivacyAcknowledgementInput) =>
      acknowledgePrivacy(input),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: queryKeys.credential(userId),
      });
    },
  });
}
