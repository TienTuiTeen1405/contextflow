"use client";

import { useQuery } from "@tanstack/react-query";
import { queryKeys } from "@/lib/api/query-keys";
import { useWorkspaceUi } from "@/store/workspace-ui.store";
import { getMe, type UserProfile } from "../api/account.api";

export type { UserProfile };

export function useCurrentUser() {
  const setAuthMode = useWorkspaceUi((state) => state.setAuthMode);

  return useQuery({
    queryKey: queryKeys.me(),
    queryFn: () => getMe((mode) => setAuthMode(mode)),
  });
}
