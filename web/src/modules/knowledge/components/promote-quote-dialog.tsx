"use client";

import { useRef, useState, type FormEvent } from "react";
import { BookPlus } from "lucide-react";
import { AlertBanner, useToast } from "@/components/feedback";
import {
  Badge,
  Button,
  Dialog,
  DialogBody,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Input,
} from "@/components/ui";
import { createIdempotencyKey, getApiErrorMessage } from "@/lib/api/client";
import { useWorkspaceUi } from "@/store/workspace-ui.store";
import { usePromoteQuote } from "../hooks/use-knowledge-items";

export interface PromoteQuoteTarget {
  quoteRefId: string;
  snapshotText: string;
  sourceKind: string;
}

export interface PromoteQuoteDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  userId: string;
  projectId: string;
  quote: PromoteQuoteTarget | null;
}

export function PromoteQuoteDialog({
  open,
  onOpenChange,
  userId,
  projectId,
  quote,
}: PromoteQuoteDialogProps) {
  const { toast } = useToast();
  const setRightPanelTab = useWorkspaceUi((state) => state.setRightPanelTab);
  const promoteMutation = usePromoteQuote(userId, projectId);

  const [title, setTitle] = useState("");
  const [userConfirmed, setUserConfirmed] = useState(false);
  const [validationError, setValidationError] = useState<string | null>(null);
  const idempotencyRef = useRef<{ signature: string; key: string } | null>(
    null,
  );

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    if (!quote) return;
    if (!userConfirmed) {
      setValidationError(
        "Bạn cần tick xác nhận trước khi đưa trích dẫn vào Knowledge Base.",
      );
      return;
    }
    setValidationError(null);

    const payload = {
      userConfirmed: true,
      title: title.trim() || null,
    };

    const signature = JSON.stringify({
      quoteRefId: quote.quoteRefId,
      payload,
    });
    if (
      !idempotencyRef.current ||
      idempotencyRef.current.signature !== signature
    ) {
      idempotencyRef.current = {
        signature,
        key: createIdempotencyKey(),
      };
    }

    promoteMutation.mutate(
      {
        quoteRefId: quote.quoteRefId,
        input: payload,
        idempotencyKey: idempotencyRef.current.key,
      },
      {
        onSuccess: () => {
          idempotencyRef.current = null;
          onOpenChange(false);
          setRightPanelTab("kb");
          toast({
            title: "Đã lưu trích dẫn vào Knowledge Base",
            variant: "success",
          });
        },
        onError: (err) => {
          toast({
            title: "Không thể Promote Quote",
            description: getApiErrorMessage(err),
            variant: "destructive",
          });
        },
      },
    );
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogHeader>
        <div className="flex items-center gap-2">
          <BookPlus size={18} className="text-primary" />
          <DialogTitle>Lưu trích dẫn vào Knowledge Base</DialogTitle>
        </div>
        <DialogDescription>
          Snapshot nguyên văn của trích dẫn sẽ được thúc đẩy thành một KB Item
          độc lập ({quote?.sourceKind ?? "QUOTE"}).
        </DialogDescription>
      </DialogHeader>

      <form onSubmit={handleSubmit}>
        <DialogBody className="space-y-3.5">
          {validationError ? (
            <AlertBanner variant="destructive" description={validationError} />
          ) : null}

          {quote ? (
            <div className="space-y-1.5 rounded-xl border border-border bg-muted/30 p-3 text-xs">
              <div className="flex items-center justify-between">
                <Badge variant="outline">{quote.sourceKind}</Badge>
                <span className="font-mono text-[10px] text-muted-foreground">
                  {quote.quoteRefId}
                </span>
              </div>
              <p className="max-h-36 overflow-y-auto whitespace-pre-wrap leading-relaxed text-foreground">
                {quote.snapshotText}
              </p>
            </div>
          ) : null}

          <label className="block space-y-1 text-sm">
            <span className="font-medium">Tiêu đề KB Item (tùy chọn)</span>
            <Input
              value={title}
              onChange={(event) => setTitle(event.target.value)}
              placeholder="Ví dụ: Chuẩn Anchor Dual-Quote"
            />
          </label>

          <label className="flex cursor-pointer items-start gap-2.5 rounded-xl border border-border p-3 text-xs">
            <input
              type="checkbox"
              checked={userConfirmed}
              onChange={(event) => setUserConfirmed(event.target.checked)}
              className="mt-0.5 h-4 w-4 accent-primary"
            />
            <span>
              Tôi xác nhận muốn tạo bản ghi Knowledge Base độc lập từ snapshot
              này.
            </span>
          </label>
        </DialogBody>

        <DialogFooter>
          <Button
            type="button"
            variant="outline"
            onClick={() => onOpenChange(false)}
            disabled={promoteMutation.isPending}
          >
            Hủy
          </Button>
          <Button type="submit" disabled={promoteMutation.isPending || !quote}>
            {promoteMutation.isPending ? "Đang lưu..." : "Lưu vào KB"}
          </Button>
        </DialogFooter>
      </form>
    </Dialog>
  );
}
