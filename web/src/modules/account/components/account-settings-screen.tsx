"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { BarChart3, KeyRound } from "lucide-react";
import { EmptyState } from "@/components/feedback/empty-state";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { ROUTES, type AccountSettingsTab } from "@/lib/routes";
import { ProfileIntelligencePanel } from "./profile-intelligence-panel";

export interface AccountSettingsScreenProps {
  initialTab: AccountSettingsTab;
}

export function AccountSettingsScreen({
  initialTab,
}: AccountSettingsScreenProps) {
  const router = useRouter();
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
          <ProfileIntelligencePanel />
        </TabsContent>

        <TabsContent value="credentials">
          <Card>
            <CardHeader>
              <CardTitle>User Credential (BYOK)</CardTitle>
              <CardDescription>
                Kết nối `/api/v1/me/credential` và
                `/api/v1/me/privacy-acknowledgements`.
              </CardDescription>
            </CardHeader>
            <CardContent>
              <EmptyState
                icon={<KeyRound size={22} />}
                title="Quản lý BYOK Credential"
                description="Đang hoàn thiện ở commit tiếp theo của FE-1."
              />
            </CardContent>
          </Card>
        </TabsContent>

        <TabsContent value="usage">
          <Card>
            <CardHeader>
              <CardTitle>Usage Summary</CardTitle>
              <CardDescription>
                Kết nối `/api/v1/me/usage-summary` ở gói FE-2.
              </CardDescription>
            </CardHeader>
            <CardContent>
              <EmptyState
                icon={<BarChart3 size={22} />}
                title="Thống kê Usage (FE-2)"
                description="Hiển thị hạn mức ADM-07, token thực tế và ước lượng preflight."
              />
            </CardContent>
          </Card>
        </TabsContent>
      </Tabs>
    </div>
  );
}
