"use client";

import { useState } from "react";
import { ShieldAlert } from "lucide-react";
import { AlertBanner } from "@/components/feedback";
import {
  Badge,
  Button,
  Dialog,
  DialogBody,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui";
import {
  CURRENT_DISCLOSURE_VERSION,
  type DeclaredTier,
  type DisclosureScope,
} from "../api/credential.api";

export interface PrivacyDisclosureModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  scope: DisclosureScope;
  declaredTier?: DeclaredTier | null;
  mixedTierWarning?: boolean;
  disclosureVersion?: string;
  isSubmitting?: boolean;
  onConfirm: (disclosureVersion: string) => void;
}

export function PrivacyDisclosureModal({
  open,
  onOpenChange,
  scope,
  declaredTier,
  mixedTierWarning = false,
  disclosureVersion = CURRENT_DISCLOSURE_VERSION,
  isSubmitting = false,
  onConfirm,
}: PrivacyDisclosureModalProps) {
  const [checked, setChecked] = useState(false);

  const isSetup = scope === "CREDENTIAL_SETUP";

  return (
    <Dialog
      open={open}
      onOpenChange={(nextOpen) => {
        if (!nextOpen) setChecked(false);
        onOpenChange(nextOpen);
      }}
    >
      <DialogHeader>
        <div className="flex items-center gap-2">
          <ShieldAlert className="text-warning" size={20} />
          <DialogTitle>Xác nhận quyền riêng tư (Unpaid Services)</DialogTitle>
        </div>
        <DialogDescription>
          Phạm vi:{" "}
          <Badge variant="outline" className="font-mono text-[11px]">
            {scope}
          </Badge>{" "}
          · Phiên bản{" "}
          <span className="font-mono font-medium">{disclosureVersion}</span>
        </DialogDescription>
      </DialogHeader>

      <DialogBody className="space-y-4">
        <AlertBanner
          variant="warning"
          title={
            mixedTierWarning
              ? "Cảnh báo Mixed-Tier (Paid Key + Platform Free/Unknown)"
              : isSetup
                ? `Lưu khóa ở tier ${declaredTier ?? "FREE/UNKNOWN"}`
                : "Thao tác workspace sử dụng dịch vụ không trả phí"
          }
          description={
            mixedTierWarning
              ? "Khóa cá nhân của bạn thuộc nhóm PAID, nhưng tác vụ embedding nền của hệ thống đang chạy ở tier FREE/UNKNOWN. Theo chính sách Unpaid Services, dữ liệu gửi tới provider ở tier không trả phí có thể được nhà cung cấp dùng để cải thiện mô hình."
              : "Khi sử dụng Gemini ở tier FREE hoặc UNKNOWN, dữ liệu prompt và ngữ cảnh gửi sang Google AI Studio có thể được xử lý theo điều khoản dịch vụ miễn phí (bao gồm khả năng lưu trữ hoặc dùng để cải thiện sản phẩm của nhà cung cấp). Không gửi bí mật hoặc dữ liệu nhạy cảm nếu chưa bật thanh toán trả phí."
          }
        />

        <label className="flex cursor-pointer items-start gap-3 rounded-xl border border-border p-3 text-sm">
          <input
            type="checkbox"
            checked={checked}
            onChange={(event) => setChecked(event.target.checked)}
            className="mt-0.5 h-4 w-4 rounded border-border accent-primary"
          />
          <span>
            Tôi đã đọc, hiểu rõ rủi ro về quyền riêng tư của gói Unpaid Services
            và đồng ý tiếp tục với phiên bản thông báo{" "}
            <span className="font-mono font-semibold">{disclosureVersion}</span>
            .
          </span>
        </label>
      </DialogBody>

      <DialogFooter>
        <Button
          variant="outline"
          onClick={() => {
            setChecked(false);
            onOpenChange(false);
          }}
          disabled={isSubmitting}
        >
          Hủy
        </Button>
        <Button
          disabled={!checked || isSubmitting}
          onClick={() => onConfirm(disclosureVersion)}
        >
          {isSubmitting ? "Đang xác nhận..." : "Tôi hiểu và đồng ý"}
        </Button>
      </DialogFooter>
    </Dialog>
  );
}
