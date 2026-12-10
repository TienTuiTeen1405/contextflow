export type AccountSettingsTab = "profile" | "credentials" | "usage";

export type AdminTab =
  | "overview"
  | "users"
  | "credentials"
  | "models"
  | "settings"
  | "templates"
  | "prompts"
  | "jobs"
  | "quotas";

export const ROUTES = {
  home: "/",
  projects: "/projects",
  projectWorkspace: (projectId: string) => `/projects/${projectId}`,
  projectIntelligence: (projectId: string) =>
    `/projects/${projectId}/intelligence`,
  settings: (tab?: AccountSettingsTab) =>
    tab ? `/settings?tab=${tab}` : "/settings",
  admin: (tab?: AdminTab) => (tab ? `/admin?tab=${tab}` : "/admin"),
} as const;
