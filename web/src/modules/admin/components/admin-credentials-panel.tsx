"use client";

import { useState, type FormEvent } from "react";
import {
  CheckCircle2,
  KeyRound,
  RefreshCw,
  ShieldCheck,
  Trash2,
} from "lucide-react";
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
import { getApiErrorMessage } from "@/lib/api/client";
import type { CredentialVerifyView, DeclaredTier } from "../api/admin.api";
import {
  useAdminPlatformCredential,
  useDeletePlatformCredential,
  useEnqueueKekRotation,
  useKekRotationJob,
  useUpsertPlatformCredential,
  useVerifyPlatformCredential,
} from "../hooks/use-admin";

export interface AdminCredentialsPanelProps {
  currentUserId: string;
}

export function AdminCredentialsPanel({
  currentUserId,
}: AdminCredentialsPanelProps) {
  const { toast } = useToast();
  const {
    data: credential,
    isLoading,
    error,
  } = useAdminPlatformCredential(currentUserId);

  const verifyMutation = useVerifyPlatformCredential();
  const upsertMutation = useUpsertPlatformCredential(currentUserId);
  const deleteMutation = useDeletePlatformCredential(currentUserId);
  const rotateKekMutation = useEnqueueKekRotation(currentUserId);

  const [apiKey, setApiKey] = useState("");
  const [declaredTier, setDeclaredTier] = useState<DeclaredTier>("PAID");
  const [googleCloudProjectRef, setGoogleCloudProjectRef] = useState("");
  const [verifyResult, setVerifyResult] = useState<CredentialVerifyView | null>(
    null,
  );
  const [removeDialogOpen, setRemoveDialogOpen] = useState(false);
  const [activeKekJobId, setActiveKekJobId] = useState<string | null>(null);

  const { data: kekJob } = useKekRotationJob(currentUserId, activeKekJobId);

  if (isLoading) {
    return (
      <div className="space-y-4">
        <Skeleton className="h-44 w-full rounded-2xl" />
        <Skeleton className="h-64 w-full rounded-2xl" />
      </div>
    );
  }

  if (error) {
    return (
      <AlertBanner
        variant="destructive"
        title="Không thể tải trạng thái Platform Credential"
        description={getApiErrorMessage(error)}
      />
    );
  }

  const isConfigured = Boolean(credential?.credentialId);

  const handleVerify = () => {
    const trimmed = apiKey.trim();
    if (!trimmed) return;
    verifyMutation.mutate(
      { apiKey: trimmed },
      {
        onSuccess: (res) => {
          setVerifyResult(res);
          toast({
            title: res.valid
              ? "Platform API Key hợp lệ"
              : `Xác minh thất bại (${res.errorCode ?? "INVALID"})`,
            variant: res.valid ? "success" : "destructive",
          });
        },
        onError: (err) => {
          toast({
            title: "Không thể xác minh API Key",
            description: getApiErrorMessage(err),
            variant: "destructive",
          });
        },
      },
    );
  };

  const handleSave = (event: FormEvent) => {
    event.preventDefault();
    const trimmed = apiKey.trim();
    if (!trimmed) return;

    upsertMutation.mutate(
      {
        apiKey: trimmed,
        declaredTier,
        googleCloudProjectRef: googleCloudProjectRef.trim() || null,
      },
      {
        onSuccess: () => {
          setApiKey("");
          setVerifyResult(null);
          toast({
            title: "Đã lưu Platform Credential",
            variant: "success",
          });
        },
        onError: (err) => {
          toast({
            title: "Không thể lưu Platform Credential",
            description: getApiErrorMessage(err),
            variant: "destructive",
          });
        },
      },
    );
  };

  const handleRotateKek = () => {
    rotateKekMutation.mutate(undefined, {
      onSuccess: (job) => {
        setActiveKekJobId(job.jobId);
        toast({
          title: "Đã đưa tác vụ xoay vòng KEK vào hàng đợi",
          description: `Job ${job.jobId} (${job.status})`,
          variant: "success",
        });
      },
      onError: (err) => {
        toast({
          title: "Không thể khởi chạy xoay vòng KEK",
          description: getApiErrorMessage(err),
          variant: "destructive",
        });
      },
    });
  };

  const isKekRunning =
    kekJob?.status === "PENDING" || kekJob?.status === "PROCESSING";

  return (
    <div className="space-y-6">
      <Card>
        <CardHeader>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <CardTitle>Platform Gemini Credential (ADM-02)</CardTitle>
              <CardDescription>
                Khóa dùng cho tác vụ nền tảng (Embedding, Condensation, Chapter
                AI). Giá trị bí mật được mã hóa phong bì và không bao giờ trả về
                trình duyệt.
              </CardDescription>
            </div>
            {isConfigured ? (
              <Button
                variant="outline"
                size="sm"
                onClick={() => setRemoveDialogOpen(true)}
                className="text-destructive hover:bg-red-50"
              >
                <Trash2 size={15} />
                Gỡ khóa nền tảng
              </Button>
            ) : null}
          </div>
        </CardHeader>
        <CardContent className="space-y-4">
          {!isConfigured ? (
            <EmptyState
              icon={<KeyRound size={20} />}
              title="Chưa cấu hình Platform Credential"
              description="Thiết lập API Key nền tảng bên dưới (hoặc dùng biến môi trường fallback nếu có)."
            />
          ) : (
            <div className="grid gap-3 rounded-xl border border-border bg-muted/40 p-4 sm:grid-cols-2 lg:grid-cols-4">
              <div>
                <div className="text-xs text-muted-foreground">Khóa đã che</div>
                <div className="mt-1 font-mono text-sm font-semibold">
                  {credential?.maskedLabel ?? "****"}
                </div>
              </div>
              <div>
                <div className="text-xs text-muted-foreground">
                  Trạng thái / Tier
                </div>
                <div className="mt-1 flex flex-wrap items-center gap-1.5">
                  <Badge
                    variant={
                      credential?.status === "ACTIVE" ? "success" : "warning"
                    }
                  >
                    {credential?.status ?? "ACTIVE"}
                  </Badge>
                  <Badge variant="outline">
                    {credential?.declaredTier ?? "UNKNOWN"}
                  </Badge>
                </div>
              </div>
              <div>
                <div className="text-xs text-muted-foreground">
                  Phiên bản khóa
                </div>
                <div className="mt-1 font-mono text-sm">
                  v{credential?.credentialVersion ?? 1}
                </div>
              </div>
              <div>
                <div className="text-xs text-muted-foreground">
                  Xác minh lúc
                </div>
                <div className="mt-1 text-xs">
                  {credential?.verifiedAt
                    ? new Date(credential.verifiedAt).toLocaleString("vi-VN")
                    : "Chưa rõ"}
                </div>
              </div>
              {credential?.googleCloudProjectRef ? (
                <div className="sm:col-span-2 lg:col-span-4 text-xs text-muted-foreground">
                  Google Cloud Project Ref:{" "}
                  <span className="font-mono text-foreground">
                    {credential.googleCloudProjectRef}
                  </span>
                </div>
              ) : null}
            </div>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>
            {isConfigured
              ? "Xoay / Cập nhật Platform Credential"
              : "Thiết lập Platform Credential"}
          </CardTitle>
          <CardDescription>
            Khóa thô không bao giờ được lưu trên trình duyệt. Khi lưu mới,
            credential cũ sẽ tự động chuyển sang trạng thái ROTATED. Trong chế
            độ MOCK cục bộ, nhập{" "}
            <span className="font-mono">mock-provider-credential</span> để xác
            minh thành công.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSave} className="space-y-4">
            <label className="block space-y-1.5 text-sm">
              <span className="font-medium">Gemini API Key nền tảng</span>
              <Input
                type="password"
                autoComplete="off"
                value={apiKey}
                onChange={(event) => {
                  setApiKey(event.target.value);
                  setVerifyResult(null);
                }}
                placeholder="AIza... hoặc mock-provider-credential"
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
                  <option value="PAID">PAID (Đã bật thanh toán)</option>
                  <option value="FREE">FREE (Miễn phí)</option>
                  <option value="UNKNOWN">UNKNOWN (Chưa rõ)</option>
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
                    `Xác minh khóa thất bại (${verifyResult.errorCode ?? "UNKNOWN"}).`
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
                {verifyMutation.isPending
                  ? "Đang kiểm tra..."
                  : "Kiểm tra khóa"}
              </Button>
              <Button
                type="submit"
                disabled={!apiKey.trim() || upsertMutation.isPending}
              >
                {upsertMutation.isPending
                  ? "Đang lưu..."
                  : isConfigured
                    ? "Xoay & lưu khóa"
                    : "Lưu khóa"}
              </Button>
            </div>
          </form>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <CardTitle>Xoay vòng khóa mã hóa chủ KEK (Async)</CardTitle>
              <CardDescription>
                Khởi chạy job nền{" "}
                <span className="font-mono">CREDENTIAL_KEK_ROTATION</span> để
                bọc lại DEK của toàn bộ credential sang phiên bản KEK hiện hành
                mà không cần giải mã API key gốc.
              </CardDescription>
            </div>
            <Button
              onClick={handleRotateKek}
              disabled={rotateKekMutation.isPending || isKekRunning}
            >
              <RefreshCw
                size={16}
                className={isKekRunning ? "animate-spin" : undefined}
              />
              {rotateKekMutation.isPending || isKekRunning
                ? "Đang xoay KEK..."
                : "Khởi chạy xoay KEK"}
            </Button>
          </div>
        </CardHeader>
        {kekJob ? (
          <CardContent>
            <div className="grid gap-3 rounded-xl border border-border bg-muted/40 p-4 sm:grid-cols-2 lg:grid-cols-5">
              <div>
                <div className="text-xs text-muted-foreground">Job ID</div>
                <div className="mt-1 truncate font-mono text-xs">
                  {kekJob.jobId}
                </div>
              </div>
              <div>
                <div className="text-xs text-muted-foreground">Trạng thái</div>
                <div className="mt-1">
                  <Badge
                    variant={
                      kekJob.status === "COMPLETED"
                        ? "success"
                        : kekJob.status === "FAILED"
                          ? "destructive"
                          : "warning"
                    }
                  >
                    {kekJob.status}
                  </Badge>
                </div>
              </div>
              <div>
                <div className="text-xs text-muted-foreground">
                  KEK mục tiêu
                </div>
                <div className="mt-1 font-mono text-sm">
                  {kekJob.targetKekVersion ?? "—"}
                </div>
              </div>
              <div>
                <div className="text-xs text-muted-foreground">
                  Tổng / Đã bọc lại
                </div>
                <div className="mt-1 font-mono text-sm">
                  {kekJob.total ?? "—"} / {kekJob.rewrapped ?? "—"}
                </div>
              </div>
              <div>
                <div className="text-xs text-muted-foreground">
                  Bỏ qua / Lỗi
                </div>
                <div className="mt-1 font-mono text-sm">
                  {kekJob.skipped ?? "—"} / {kekJob.errorCode ?? "0"}
                </div>
              </div>
            </div>
          </CardContent>
        ) : null}
      </Card>

      <Dialog open={removeDialogOpen} onOpenChange={setRemoveDialogOpen}>
        <DialogHeader>
          <DialogTitle>Gỡ Platform Credential</DialogTitle>
          <DialogDescription>
            Thao tác này sẽ xóa bản sao mã hóa của khóa nền tảng và đánh dấu
            REMOVED. Các tác vụ embedding/condensation sẽ tạm dừng trừ khi có
            biến môi trường fallback.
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
                  toast({
                    title: "Đã gỡ Platform Credential",
                    variant: "success",
                  });
                },
                onError: (err) => {
                  toast({
                    title: "Không thể gỡ Platform Credential",
                    description: getApiErrorMessage(err),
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
