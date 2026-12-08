import type { AdminTab } from "@/lib/routes";
import { AdminPortalScreen } from "@/modules/admin";

const VALID_TABS: ReadonlySet<AdminTab> = new Set([
  "overview",
  "users",
  "credentials",
  "models",
  "settings",
  "templates",
  "prompts",
  "jobs",
  "quotas",
]);

function parseTab(raw: string | string[] | undefined): AdminTab {
  const value = Array.isArray(raw) ? raw[0] : raw;
  if (value && VALID_TABS.has(value as AdminTab)) {
    return value as AdminTab;
  }
  return "overview";
}

export default async function AdminPage({
  searchParams,
}: {
  searchParams: Promise<Record<string, string | string[] | undefined>>;
}) {
  const resolved = await searchParams;
  const tab = parseTab(resolved.tab);
  return <AdminPortalScreen key={tab} initialTab={tab} />;
}
