import { apiRequest } from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";

export type UserProfile = components["schemas"]["UserProfile"];
export type ProfilePatch = components["schemas"]["ProfilePatch"];
export type ThemePreference = components["schemas"]["ThemePreference"];
export type PersonalIntelligenceView =
  components["schemas"]["PersonalIntelligenceView"];
export type PersonalIntelligenceUpdateInput =
  components["schemas"]["PersonalIntelligenceUpdateInput"];
export type SkillView = components["schemas"]["SkillView"];
export type SkillCreateInput = components["schemas"]["SkillCreateInput"];
export type SkillPatchInput = components["schemas"]["SkillPatchInput"];

export function getMe(onAuthMode?: (mode: string) => void): Promise<UserProfile> {
  return apiRequest<UserProfile>("/api/v1/me", { onAuthMode });
}

export function patchMe(input: ProfilePatch): Promise<UserProfile> {
  return apiRequest<UserProfile>("/api/v1/me", {
    method: "PATCH",
    json: input,
  });
}

export function getPersonalIntelligence(): Promise<PersonalIntelligenceView> {
  return apiRequest<PersonalIntelligenceView>(
    "/api/v1/me/personal-intelligence",
  );
}

export function putPersonalIntelligence(
  input: PersonalIntelligenceUpdateInput,
): Promise<PersonalIntelligenceView> {
  return apiRequest<PersonalIntelligenceView>(
    "/api/v1/me/personal-intelligence",
    {
      method: "PUT",
      json: input,
    },
  );
}

export function createPersonalSkill(
  input: SkillCreateInput,
): Promise<SkillView> {
  return apiRequest<SkillView>("/api/v1/me/personal-skills", {
    method: "POST",
    json: input,
  });
}

export function patchPersonalSkill(
  skillId: string,
  input: SkillPatchInput,
): Promise<SkillView> {
  return apiRequest<SkillView>(
    `/api/v1/me/personal-skills/${encodeURIComponent(skillId)}`,
    {
      method: "PATCH",
      json: input,
    },
  );
}

export function deletePersonalSkill(skillId: string): Promise<void> {
  return apiRequest<void>(
    `/api/v1/me/personal-skills/${encodeURIComponent(skillId)}`,
    {
      method: "DELETE",
    },
  );
}
