"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { queryKeys } from "@/lib/api/query-keys";
import {
  createPersonalSkill,
  deletePersonalSkill,
  getPersonalIntelligence,
  patchMe,
  patchPersonalSkill,
  putPersonalIntelligence,
  type PersonalIntelligenceUpdateInput,
  type ProfilePatch,
  type SkillCreateInput,
  type SkillPatchInput,
} from "../api/account.api";

export function useUpdateProfile() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (input: ProfilePatch) => patchMe(input),
    onSuccess: (updated) => {
      queryClient.setQueryData(queryKeys.me(), updated);
    },
  });
}

export function usePersonalIntelligence(userId?: string) {
  return useQuery({
    queryKey: queryKeys.personalIntelligence(userId ?? "anonymous"),
    queryFn: () => getPersonalIntelligence(),
    enabled: Boolean(userId),
  });
}

export function useUpdatePersonalIntelligence(userId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (input: PersonalIntelligenceUpdateInput) =>
      putPersonalIntelligence(input),
    onSuccess: (updated) => {
      queryClient.setQueryData(
        queryKeys.personalIntelligence(userId),
        updated,
      );
      void queryClient.invalidateQueries({ queryKey: queryKeys.me() });
    },
  });
}

export function useCreatePersonalSkill(userId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (input: SkillCreateInput) => createPersonalSkill(input),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: queryKeys.personalIntelligence(userId),
      });
    },
  });
}

export function useUpdatePersonalSkill(userId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({
      skillId,
      input,
    }: {
      skillId: string;
      input: SkillPatchInput;
    }) => patchPersonalSkill(skillId, input),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: queryKeys.personalIntelligence(userId),
      });
    },
  });
}

export function useDeletePersonalSkill(userId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (skillId: string) => deletePersonalSkill(skillId),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: queryKeys.personalIntelligence(userId),
      });
    },
  });
}
