import { apiRequest } from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";

export const CURRENT_DISCLOSURE_VERSION = "v1";

export type UserCredentialStatusView =
  components["schemas"]["UserCredentialStatusView"];
export type CredentialVerifyInput =
  components["schemas"]["CredentialVerifyInput"];
export type CredentialVerifyView =
  components["schemas"]["CredentialVerifyView"];
export type CredentialUpsertInput =
  components["schemas"]["CredentialUpsertInput"];
export type PrivacyAcknowledgementInput =
  components["schemas"]["PrivacyAcknowledgementInput"];
export type PrivacyAcknowledgementView =
  components["schemas"]["PrivacyAcknowledgementView"];
export type DeclaredTier = components["schemas"]["DeclaredTier"];
export type DisclosureScope = components["schemas"]["DisclosureScope"];

export function getCredentialStatus(): Promise<UserCredentialStatusView> {
  return apiRequest<UserCredentialStatusView>("/api/v1/me/credential");
}

export function verifyCredential(
  input: CredentialVerifyInput,
): Promise<CredentialVerifyView> {
  return apiRequest<CredentialVerifyView>("/api/v1/me/credential/verify", {
    method: "POST",
    json: input,
  });
}

export function upsertCredential(
  input: CredentialUpsertInput,
): Promise<UserCredentialStatusView> {
  return apiRequest<UserCredentialStatusView>("/api/v1/me/credential", {
    method: "PUT",
    json: input,
  });
}

export function deleteCredential(): Promise<void> {
  return apiRequest<void>("/api/v1/me/credential", {
    method: "DELETE",
  });
}

export function acknowledgePrivacy(
  input: PrivacyAcknowledgementInput,
): Promise<PrivacyAcknowledgementView> {
  return apiRequest<PrivacyAcknowledgementView>(
    "/api/v1/me/privacy-acknowledgements",
    {
      method: "POST",
      json: input,
    },
  );
}
