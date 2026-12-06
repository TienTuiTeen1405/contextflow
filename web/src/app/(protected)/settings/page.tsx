import type { AccountSettingsTab } from "@/lib/routes";
import { AccountSettingsScreen } from "@/modules/account";

const VALID_TABS: ReadonlySet<AccountSettingsTab> = new Set([
  "profile",
  "credentials",
  "usage",
]);

function parseTab(raw: string | string[] | undefined): AccountSettingsTab {
  const value = Array.isArray(raw) ? raw[0] : raw;
  if (value && VALID_TABS.has(value as AccountSettingsTab)) {
    return value as AccountSettingsTab;
  }
  return "profile";
}

export default async function AccountSettingsPage({
  searchParams,
}: {
  searchParams: Promise<Record<string, string | string[] | undefined>>;
}) {
  const resolved = await searchParams;
  const tab = parseTab(resolved.tab);
  return <AccountSettingsScreen key={tab} initialTab={tab} />;
}
