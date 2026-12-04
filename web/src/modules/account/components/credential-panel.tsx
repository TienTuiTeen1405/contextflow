"use client";

import { useState, type FormEvent } from "react";
import { CheckCircle2, KeyRound, ShieldCheck, Trash2 } from "lucide-react";
import {
  AlertBanner,
  EmptyState,
  Skeleton,
  useToast,
} from "@/components/feedback";
import {
  Badge,
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
  Dialog,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Input,
  Select,
} from "@/components/ui";
import { getApiErrorMessage, hasApiErrorCode } from "@/lib/api/client";
import {
  CURRENT_DISCLOSURE_VERSION,
  type CredentialVerifyView,
  type DeclaredTier,
} from "../api/credential.api";
import {
  useAcknowledgePrivacy,
  useCredentialStatus,
  useDeleteCredential,
  useUpsertCredential,
  useVerifyCredential,
} from "../hooks/use-credential";
import { useCurrentUser } from "../hooks/use-current-user";
import { PrivacyDisclosureModal } from "./privacy-disclosure-modal";

export function CredentialPanel() {
  const { toast } = useToast();
  const { data: profile, isLoading: profileLoading } = useCurrentUser();
  const userId = profile?.id ?? "";

  const {
    data: credential,
    isLoading: credLoading,
    error: credError,
  } = useCredentialStatus(profile?.id);

  const verifyMutation = useVerifyCredential();
  const upsertMutation = useUpsertCredential(userId);
  const deleteMutation = useDeleteCredential(userId);
  const ackMutation = useAcknowledgePrivacy(userId);

  const [apiKey, setApiKey] = useState("");
  const [declaredTier, setDeclaredTier] = useState<DeclaredTier>("FREE");
  const [googleCloudProjectRef, setGoogleCloudProjectRef] = useState("");
  const [verifyResult, setVerifyResult] = useState<CredentialVerifyView | null>(
    null,
  );
  const [setupDisclosureOpen, setSetupDisclosureOpen] = useState(false);
  const [workspaceDisclosureOpen, setWorkspaceDisclosureOpen] = useState(false);
  const [removeDialogOpen, setRemoveDialogOpen] = useState(false);

  if (profileLoading || credLoading) {
    return (
      <div className="space-y-4">
        <Skeleton className="h-44 w-full rounded-2xl" />
        <Skeleton className="h-64 w-full rounded-2xl" />
      </div>
    );
  }

  if (credError) {
    return (
      <AlertBanner
        variant="destructive"
        title="Không thể tải trạng thái API Key"
        description={getApiErrorMessage(credError)}
      />
    );
  }

  const handleVerify = () => {
    const trimmedKey = apiKey.trim();
    if (!trimmedKey) return;

    verifyMutation.mutate(
      { apiKey: trimmedKey },
      {
        onSuccess: (res) => {
          setVerifyResult(res);
          toast({
            title: res.valid
              ? "API Key hợp lệ"
              : `Xác minh thất bại (${res.errorCode ?? "INVALID"})`,
            variant: res.valid ? "success" : "destructive",
          });
        },
        onError: (error) => {
          toast({
            title: "Không thể xác minh API Key",
            description: getApiErrorMessage(error),
            variant: "destructive",
          });
        },
      },
    );
  };

  const executeSaveCredential = (disclosureVersion?: string) => {
    const trimmedKey = apiKey.trim();
    if (!trimmedKey) return;

    upsertMutation.mutate(
      {
        apiKey: trimmedKey,
        declaredTier,
        googleCloudProjectRef: googleCloudProjectRef.trim() || null,
        disclosureVersionAcknowledged: disclosureVersion ?? null,
      },
      {
        onSuccess: (saved) => {
          setApiKey("");
          setVerifyResult(null);
          setSetupDisclosureOpen(false);
          toast({
            title: "Đã lưu và kích hoạt API Key",
            description: saved.disclosureRequired
              ? "Vui lòng xác nhận quyền riêng tư cho thao tác workspace."
              : undefined,
            variant: "success",
          });
        },
        onError: (error) => {
          if (hasApiErrorCode(error, "DISCLOSURE_REQUIRED")) {
            setSetupDisclosureOpen(true);
            return;
          }
          toast({
            title: "Không thể lưu API Key",
            description: getApiErrorMessage(error),
            variant: "destructive",
          });
        },
      },
    );
  };

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    executeSaveCredential();
  };

  return (
    <div className="space-y-6">
      <Card>
        <CardHeader>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <CardTitle>Trạng thái khóa BYOK hiện tại</CardTitle>
              <CardDescription>
                Khóa cá nhân được mã hóa phong bì (AES-256-GCM) và chỉ dùng cho
                phiên chat của chính bạn.
              </CardDescription>
            </div>
            {credential?.configured ? (
              <Button
                variant="outline"
                size="sm"
                onClick={() => setRemoveDialogOpen(true)}
                className="text-destructive hover:bg-red-50"
              >
                <Trash2 size={15} />
                Gỡ khóa
              </Button>
            ) : null}
          </div>
        </CardHeader>
        <CardContent className="space-y-4">
          {!credential?.configured ? (
            <EmptyState
              icon={<KeyRound size={20} />}
              title="Chưa cấu hình API Key"
              description="Thêm Gemini API key bên dưới để có thể gửi yêu cầu chat AI trong workspace."
            />
          ) : (
            <>
              <div className="grid gap-3 rounded-xl border border-border bg-muted/40 p-4 sm:grid-cols-2 lg:grid-cols-4">
                <div>
                  <div className="text-xs text-muted-foreground">Khóa đã che</div>
                  <div className="mt-1 font-mono text-sm font-semibold">
                    {credential.maskedLabel ?? "****"}
                  </div>
                </div>
                <div>
                  <div className="text-xs text-muted-foreground">
                    Trạng thái / Tier
                  </div>
                  <div className="mt-1 flex flex-wrap items-center gap-1.5">
                    <Badge
                      variant={
                        credential.status === "ACTIVE" ? "success" : "warning"
                      }
                    >
                      {credential.status ?? "ACTIVE"}
                    </Badge>
                    <Badge variant="outline">
                      {credential.declaredTier ?? "UNKNOWN"}
                    </Badge>
                  </div>
                </div>
                <div>
                  <div className="text-xs text-muted-foreground">
                    Phiên bản khóa
                  </div>
                  <div className="mt-1 font-mono text-sm">
                    v{credential.credentialVersion ?? 1}
                  </div>
                </div>
                <div>
                  <div className="text-xs text-muted-foreground">
                    Xác minh lúc
                  </div>
                  <div className="mt-1 text-xs">
                    {credential.verifiedAt
                      ? new Date(credential.verifiedAt).toLocaleString("vi-VN")
                      : "Chưa rõ"}
                  </div>
                </div>
              </div>

              {credential.googleCloudProjectRef ? (
                <div className="text-xs text-muted-foreground">
                  Google Cloud Project Ref:{" "}
                  <span className="font-mono text-foreground">
                    {credential.googleCloudProjectRef}
                  </span>
                </div>
              ) : null}

              {credential.disclosureRequired ? (
                <AlertBanner
                  variant="warning"
                  title="Cần xác nhận quyền riêng tư để chat"
                  description="Khóa hiện tại (hoặc tầng hiệu dụng) thuộc nhóm FREE/UNKNOWN. Bạn cần xác nhận phạm vi WORKSPACE_OPERATION trước khi gửi chat."
                  action={
                    <Button
                      size="sm"
                      onClick={() => setWorkspaceDisclosureOpen(true)}
                    >
                      Xác nhận ngay
                    </Button>
                  }
                />
              ) : (
                <AlertBanner
                  variant="success"
                  description="Khóa đã sẵn sàng cho các phiên Chat Main trong workspace."
                />
              )}
            </>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>
            {credential?.configured
              ? "Xoay / Cập nhật API Key"
              : "Thiết lập API Key mới"}
          </CardTitle>
          <CardDescription>
            Khóa thô không bao giờ được lưu trên trình duyệt. Khi xoay khóa,
            phiên bản khóa mới sẽ thay thế phiên bản cũ.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSubmit} className="space-y-4">
            <label className="block space-y-1.5 text-sm">
              <span className="font-medium">Gemini API Key</span>
              <Input
                type="password"
                autoComplete="off"
                value={apiKey}
                onChange={(event) => {
                  setApiKey(event.target.value);
                  setVerifyResult(null);
                }}
                placeholder="AIza..."
                required
              />
            </label>

            <div className="grid gap-4 sm:grid-cols-2">
              <label className="block space-y-1.5 text-sm">
                <span className="font-medium">Declared Tier</span>
                <Select
                  value={declaredTier}
                  onChange={(event) =>
                    setDeclaredTier(event.target.value as DeclaredTier)
                  }
                >
                  <option value="FREE">FREE (Miễn phí — cần disclosure)</option>
                  <option value="PAID">PAID (Đã bật thanh toán)</option>
                  <option value="UNKNOWN">UNKNOWN (Chưa rõ — cần disclosure)</option>
                </Select>
              </label>

              <label className="block space-y-1.5 text-sm">
                <span className="font-medium">
                  Google Cloud Project Ref (tùy chọn)
                </span>
                <Input
                  value={googleCloudProjectRef}
                  onChange={(event) =>
                    setGoogleCloudProjectRef(event.target.value)
                  }
                  placeholder="my-gcp-project-id"
                />
              </label>
            </div>

            {verifyResult ? (
              <AlertBanner
                variant={verifyResult.valid ? "success" : "destructive"}
                description={
                  verifyResult.valid ? (
                    <span className="flex items-center gap-1.5">
                      <CheckCircle2 size={16} />
                      Khóa hợp lệ (capabilityStatus:{" "}
                      <span className="font-mono">
                        {verifyResult.capabilityStatus}
                      </span>
                      ).
                    </span>
                  ) : (
                    `Xác minh khóa không thành công (${verifyResult.errorCode ?? "UNKNOWN"}).`
                  )
                }
              />
            ) : null}

            <div className="flex flex-wrap items-center justify-end gap-2">
              <Button
                variant="outline"
                onClick={handleVerify}
                disabled={!apiKey.trim() || verifyMutation.isPending}
              >
                <ShieldCheck size={16} />
                {verifyMutation.isPending ? "Đang kiểm tra..." : "Kiểm tra khóa"}
              </Button>
              <Button
                type="submit"
                disabled={!apiKey.trim() || upsertMutation.isPending}
              >
                {upsertMutation.isPending
                  ? "Đang lưu..."
                  : credential?.configured
                    ? "Xoay & lưu khóa"
                    : "Lưu khóa"}
              </Button>
            </div>
          </form>
        </CardContent>
      </Card>

      <PrivacyDisclosureModal
        key={`setup-${String(setupDisclosureOpen)}`}
        open={setupDisclosureOpen}
        onOpenChange={setSetupDisclosureOpen}
        scope="CREDENTIAL_SETUP"
        declaredTier={declaredTier}
        isSubmitting={upsertMutation.isPending}
        onConfirm={(version) => executeSaveCredential(version)}
      />

      <PrivacyDisclosureModal
        key={`workspace-${String(workspaceDisclosureOpen)}`}
        open={workspaceDisclosureOpen}
        onOpenChange={setWorkspaceDisclosureOpen}
        scope="WORKSPACE_OPERATION"
        declaredTier={credential?.declaredTier}
        isSubmitting={ackMutation.isPending}
        onConfirm={(version) => {
          if (!credential?.credentialId || !credential.credentialVersion) {
            return;
          }
          ackMutation.mutate(
            {
              credentialId: credential.credentialId,
              credentialVersion: credential.credentialVersion,
              disclosureVersion: version || CURRENT_DISCLOSURE_VERSION,
              scope: "WORKSPACE_OPERATION",
            },
            {
              onSuccess: () => {
                setWorkspaceDisclosureOpen(false);
                toast({
                  title: "Đã xác nhận quyền riêng tư",
                  variant: "success",
                });
              },
              onError: (error) => {
                toast({
                  title: "Không thể ghi nhận xác nhận",
                  description: getApiErrorMessage(error),
                  variant: "destructive",
                });
              },
            },
          );
        }}
      />

      <Dialog open={removeDialogOpen} onOpenChange={setRemoveDialogOpen}>
        <DialogHeader>
          <DialogTitle>Gỡ API Key cá nhân</DialogTitle>
          <DialogDescription>
            Thao tác này sẽ xóa khóa khỏi phiên bản hiện hành và hủy các yêu cầu
            chat đang mở (nếu có). Bạn có chắc chắn muốn gỡ khóa?
          </DialogDescription>
        </DialogHeader>
        <DialogFooter>
          <Button
            variant="outline"
            onClick={() => setRemoveDialogOpen(false)}
            disabled={deleteMutation.isPending}
          >
            Hủy
          </Button>
          <Button
            variant="destructive"
            disabled={deleteMutation.isPending}
            onClick={() => {
              deleteMutation.mutate(undefined, {
                onSuccess: () => {
                  setRemoveDialogOpen(false);
                  toast({ title: "Đã gỡ API Key", variant: "success" });
                },
                onError: (error) => {
                  toast({
                    title: "Không thể gỡ API Key",
                    description: getApiErrorMessage(error),
                    variant: "destructive",
                  });
                },
              });
            }}
          >
            {deleteMutation.isPending ? "Đang gỡ..." : "Xác nhận gỡ"}
          </Button>
        </DialogFooter>
      </Dialog>
    </div>
  );
}
