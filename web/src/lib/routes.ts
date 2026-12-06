export type AccountSettingsTab = "profile" | "credentials" | "usage";

export const ROUTES = {
  home: "/",
  projects: "/projects",
  projectWorkspace: (projectId: string) => `/projects/${projectId}`,
  projectIntelligence: (projectId: string) =>
    `/projects/${projectId}/intelligence`,
  settings: (tab?: AccountSettingsTab) =>
    tab ? `/settings?tab=${tab}` : "/settings",
} as const;
