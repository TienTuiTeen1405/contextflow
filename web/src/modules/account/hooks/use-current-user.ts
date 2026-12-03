"use client";

import { useQuery } from "@tanstack/react-query";
import { apiRequest } from "@/lib/api/client";
import type { components } from "@/lib/api/generated/public";
import { queryKeys } from "@/lib/api/query-keys";
import { useWorkspaceUi } from "@/store/workspace-ui.store";

export type UserProfile = components["schemas"]["UserProfile"];

export function useCurrentUser() {
  const setAuthMode = useWorkspaceUi((state) => state.setAuthMode);

  return useQuery({
    queryKey: queryKeys.me(),
    queryFn: () =>
      apiRequest<UserProfile>("/api/v1/me", {
        onAuthMode: (mode) => setAuthMode(mode),
      }),
  });
}
