"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { ExportButton } from "@/modules/export";
import { useCurrentUser } from "../hooks/use-current-user";
import { ROUTES, type AccountSettingsTab } from "@/lib/routes";
import { CredentialPanel } from "./credential-panel";
import { ProfileIntelligencePanel } from "./profile-intelligence-panel";
import { UsageSummaryPanel } from "./usage-summary-panel";

export interface AccountSettingsScreenProps {
  initialTab: AccountSettingsTab;
}

export function AccountSettingsScreen({
  initialTab,
}: AccountSettingsScreenProps) {
  const router = useRouter();
  const { data: user } = useCurrentUser();
  const [tab, setTab] = useState<AccountSettingsTab>(initialTab);

  const handleTabChange = (next: string) => {
    const validTab = next as AccountSettingsTab;
    setTab(validTab);
    router.replace(ROUTES.settings(validTab));
  };

  return (
    <div className="mx-auto max-w-5xl px-6 py-8">
      <div className="mb-6">
        <h1 className="text-2xl font-semibold">Cài đặt tài khoản</h1>
        <p className="mt-1 text-sm text-muted-foreground">
          Quản lý hồ sơ cá nhân, Personal Intelligence, API Key BYOK và hạn mức
          sử dụng.
        </p>
      </div>

      <Tabs value={tab} onValueChange={handleTabChange}>
        <TabsList>
          <TabsTrigger value="profile">Hồ sơ &amp; AI cá nhân</TabsTrigger>
          <TabsTrigger value="credentials">API Key (BYOK)</TabsTrigger>
          <TabsTrigger value="usage">Hạn mức &amp; Usage</TabsTrigger>
        </TabsList>

        <TabsContent value="profile">
          {user && (
            <div className="mb-3 flex justify-end">
              <ExportButton
                userId={user.id}
                targets={[{ exportScope: "PERSONAL_INTELLIGENCE" }]}
              />
            </div>
          )}
          <ProfileIntelligencePanel />
        </TabsContent>

        <TabsContent value="credentials">
          <CredentialPanel />
        </TabsContent>

        <TabsContent value="usage">
          <UsageSummaryPanel />
        </TabsContent>
      </Tabs>
    </div>
  );
}
