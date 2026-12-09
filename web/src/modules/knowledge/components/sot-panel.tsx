"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";
import {
  Ban,
  CheckCircle2,
  ExternalLink,
  Plus,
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
  Dialog,
  DialogBody,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Input,
  Select,
  Switch,
  Textarea,
} from "@/components/ui";
import { createIdempotencyKey, getApiErrorMessage } from "@/lib/api/client";
import { useWorkspaceUi } from "@/store/workspace-ui.store";
import type {
  SotDecisionCreateInput,
  SotDecisionEvidenceInput,
  SotDecisionStatus,
  SotDecisionView,
  SotEvidenceKind,
} from "../api/sot.api";
import {
  useCreateSotDecision,
  useRevokeSotDecision,
  useSotDecisions,
  useSupersedeSotDecision,
} from "../hooks/use-sot";
import { findMatchingActiveSot } from "../lib/sot-suggestion";

export interface SotQuickTurnOption {
  id: string;
  sequenceNo: number;
}

export interface SotQuickKbOption {
  id: string;
  title?: string | null;
}

export interface SotDraftInput {
  action?: "CREATE" | "SUPERSEDE";
  title: string;
  scopeDescription: string;
  decisionContent: string;
  rationale: string;
  evidences: SotDecisionEvidenceInput[];
  targetTitle?: string | null;
}

export interface SotPanelProps {
  userId: string;
  projectId: string;
  stageTurns?: SotQuickTurnOption[];
  kbItems?: SotQuickKbOption[];
}

function getSotStatusVariant(
  status: SotDecisionStatus,
): "success" | "warning" | "secondary" {
  if (status === "ACTIVE") return "success";
  if (status === "SUPERSEDED") return "warning";
  return "secondary";
}

export function SotFormDialog({
  open,
  onOpenChange,
  supersededDecision,
  initialDraft,
  activeDecisions = [],
  stageTurns,
  kbItems,
  isSubmitting,
  onSubmit,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  supersededDecision?: SotDecisionView | null;
  initialDraft?: SotDraftInput | null;
  activeDecisions?: SotDecisionView[];
  stageTurns: SotQuickTurnOption[];
  kbItems: SotQuickKbOption[];
  isSubmitting: boolean;
  onSubmit: (
    values: SotDecisionCreateInput,
    idempotencyKey: string,
    supersedeDecisionId?: string | null,
  ) => void;
}) {
  const activeCandidates = activeDecisions.filter((d) => d.status === "ACTIVE");
  const matchedActive =
    !supersededDecision && initialDraft
      ? findMatchingActiveSot(activeCandidates, {
          action: initialDraft.action ?? "CREATE",
          title: initialDraft.title,
          scopeDescription: initialDraft.scopeDescription,
          decisionContent: initialDraft.decisionContent,
          rationale: initialDraft.rationale,
          targetTitle: initialDraft.targetTitle ?? null,
        })
      : null;

  const [mode, setMode] = useState<"create" | "supersede">(
    supersededDecision || initialDraft?.action === "SUPERSEDE"
      ? "supersede"
      : "create",
  );
  const [selectedSupersedeId, setSelectedSupersedeId] = useState(
    supersededDecision?.id ?? matchedActive?.id ?? "",
  );
  const [title, setTitle] = useState(
    initialDraft?.title ?? supersededDecision?.title ?? "",
  );
  const [scopeDescription, setScopeDescription] = useState(
    initialDraft?.scopeDescription ??
      supersededDecision?.scopeDescription ??
      "",
  );
  const [decisionContent, setDecisionContent] = useState(
    initialDraft?.decisionContent ??
      supersededDecision?.decisionContent ??
      "",
  );
  const [rationale, setRationale] = useState(
    initialDraft?.rationale ?? supersededDecision?.rationale ?? "",
  );
  const [evidences, setEvidences] = useState<SotDecisionEvidenceInput[]>(
    initialDraft?.evidences.length
      ? initialDraft.evidences
      : supersededDecision
        ? supersededDecision.evidences.map((ev) => ({
            evidenceKind: ev.evidenceKind,
            evidenceSourceId: ev.evidenceSourceId,
            displayLabel: ev.displayLabel ?? null,
          }))
        : [],
  );
  const [userConfirmed, setUserConfirmed] = useState(false);

  const [newKind, setNewKind] = useState<SotEvidenceKind>("MAIN_TURN");
  const [newSourceId, setNewSourceId] = useState("");
  const [newLabel, setNewLabel] = useState("");
  const [formError, setFormError] = useState<string | null>(null);

  const idempotencyRef = useRef<{ signature: string; key: string } | null>(
    null,
  );

  const addEvidence = () => {
    const trimmedId = newSourceId.trim();
    if (!trimmedId) {
      setFormError("Vui lòng nhập hoặc chọn UUID nguồn bằng chứng.");
      return;
    }
    const alreadyExists = evidences.some(
      (ev) =>
        ev.evidenceKind === newKind &&
        ev.evidenceSourceId.toLowerCase() === trimmedId.toLowerCase(),
    );
    if (alreadyExists) {
      setFormError("Bằng chứng này đã tồn tại trong danh sách.");
      return;
    }
    setEvidences((prev) => [
      ...prev,
      {
        evidenceKind: newKind,
        evidenceSourceId: trimmedId,
        displayLabel: newLabel.trim() || null,
      },
    ]);
    setNewSourceId("");
    setNewLabel("");
    setFormError(null);
  };

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    if (
      !title.trim() ||
      !scopeDescription.trim() ||
      !decisionContent.trim() ||
      !rationale.trim()
    ) {
      setFormError("Vui lòng điền đầy đủ Tiêu đề, Phạm vi, Nội dung và Lý do.");
      return;
    }
    if (evidences.length === 0) {
      setFormError("Cần tối thiểu 1 bằng chứng (Evidence) cho quyết định SoT.");
      return;
    }
    if (!userConfirmed) {
      setFormError("Bạn cần tick xác nhận trước khi lưu Source of Truth.");
      return;
    }
    const effectiveSupersedeId =
      supersededDecision?.id ??
      (mode === "supersede" ? selectedSupersedeId.trim() : null);
    if (!supersededDecision && mode === "supersede" && !effectiveSupersedeId) {
      setFormError("Vui lòng chọn quyết định SoT hiện hành cần thay thế.");
      return;
    }
    setFormError(null);

    const payload: SotDecisionCreateInput = {
      userConfirmed: true,
      title: title.trim(),
      scopeDescription: scopeDescription.trim(),
      decisionContent: decisionContent.trim(),
      rationale: rationale.trim(),
      evidences,
    };

    const signature = JSON.stringify({
      mode: effectiveSupersedeId ?? "create",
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

    onSubmit(payload, idempotencyRef.current.key, effectiveSupersedeId);
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange} className="max-w-2xl">
      <DialogHeader>
        <DialogTitle>
          {supersededDecision
            ? "Thay thế quyết định Source of Truth (Supersede)"
            : "Tạo quyết định Source of Truth (SoT)"}
        </DialogTitle>
        <DialogDescription>
          {supersededDecision
            ? `Quyết định "${supersededDecision.title}" sẽ chuyển sang SUPERSEDED sau khi quyết định mới được xác nhận.`
            : "Mọi quyết định SoT phải gắn tối thiểu 1 bằng chứng (Turn hoặc KB Item) và có xác nhận của bạn."}
        </DialogDescription>
      </DialogHeader>
      <form onSubmit={handleSubmit}>
        <DialogBody className="max-h-[70vh] space-y-3.5 overflow-y-auto">
          {formError ? (
            <AlertBanner variant="destructive" description={formError} />
          ) : null}

          {!supersededDecision && activeCandidates.length > 0 ? (
            <div className="space-y-2 rounded-xl border border-border bg-muted/20 p-3 text-xs">
              <div className="font-semibold uppercase tracking-wide text-muted-foreground">
                Hình thức chốt quyết định
              </div>
              <div className="grid gap-2 sm:grid-cols-2">
                <label className="flex cursor-pointer items-center gap-2 rounded-lg border border-border bg-surface px-2.5 py-2">
                  <input
                    type="radio"
                    name="sot-mode"
                    checked={mode === "create"}
                    onChange={() => setMode("create")}
                    className="accent-primary"
                  />
                  <span>Tạo quyết định SoT mới</span>
                </label>
                <label className="flex cursor-pointer items-center gap-2 rounded-lg border border-border bg-surface px-2.5 py-2">
                  <input
                    type="radio"
                    name="sot-mode"
                    checked={mode === "supersede"}
                    onChange={() => setMode("supersede")}
                    className="accent-primary"
                  />
                  <span>Thay thế (Supersede) SoT hiện hành</span>
                </label>
              </div>
              {mode === "supersede" ? (
                <Select
                  aria-label="Quyết định SoT cần thay thế"
                  value={selectedSupersedeId}
                  onChange={(event) =>
                    setSelectedSupersedeId(event.target.value)
                  }
                >
                  <option value="">-- Chọn quyết định cần thay thế --</option>
                  {activeCandidates.map((item) => (
                    <option key={item.id} value={item.id}>
                      {item.title} — {item.scopeDescription}
                    </option>
                  ))}
                </Select>
              ) : null}
            </div>
          ) : null}

          <label className="block space-y-1 text-sm">
            <span className="font-medium">Tiêu đề quyết định</span>
            <Input
              value={title}
              onChange={(event) => setTitle(event.target.value)}
              placeholder="Ví dụ: Chuẩn hóa Fetch SSE + Idempotency-Key"
              required
            />
          </label>

          <label className="block space-y-1 text-sm">
            <span className="font-medium">Phạm vi áp dụng (Scope)</span>
            <Input
              value={scopeDescription}
              onChange={(event) => setScopeDescription(event.target.value)}
              placeholder="Ví dụ: Chat Main FE & Core Gateway"
              required
            />
          </label>

          <label className="block space-y-1 text-sm">
            <span className="font-medium">Nội dung quyết định</span>
            <Textarea
              rows={3}
              value={decisionContent}
              onChange={(event) => setDecisionContent(event.target.value)}
              placeholder="Mô tả chi tiết quy ước hoặc quyết định kiến trúc cần khóa làm SoT..."
              required
            />
          </label>

          <label className="block space-y-1 text-sm">
            <span className="font-medium">Lý do / Rationale</span>
            <Textarea
              rows={2}
              value={rationale}
              onChange={(event) => setRationale(event.target.value)}
              placeholder="Tại sao lựa chọn phương án này?"
              required
            />
          </label>

          <div className="space-y-2 rounded-xl border border-border bg-muted/20 p-3">
            <div className="text-xs font-semibold uppercase tracking-wide text-muted-foreground">
              Bằng chứng đi kèm ({evidences.length})
            </div>

            {evidences.length > 0 ? (
              <div className="space-y-1.5">
                {evidences.map((ev, idx) => (
                  <div
                    key={`${ev.evidenceKind}-${ev.evidenceSourceId}`}
                    className="flex items-center justify-between gap-2 rounded-lg border border-border bg-surface px-2.5 py-1.5 text-xs"
                  >
                    <div className="min-w-0 flex-1">
                      <Badge variant="outline" className="mr-1.5 text-[10px]">
                        {ev.evidenceKind}
                      </Badge>
                      <span className="font-medium">
                        {ev.displayLabel ?? ev.evidenceSourceId}
                      </span>
                      {ev.displayLabel ? (
                        <span className="ml-1.5 font-mono text-[10px] text-muted-foreground">
                          ({ev.evidenceSourceId.slice(0, 8)})
                        </span>
                      ) : null}
                    </div>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon"
                      aria-label="Xóa bằng chứng"
                      onClick={() =>
                        setEvidences((prev) =>
                          prev.filter((_, itemIdx) => itemIdx !== idx),
                        )
                      }
                    >
                      <Trash2 size={13} />
                    </Button>
                  </div>
                ))}
              </div>
            ) : (
              <p className="text-xs text-muted-foreground">
                Chưa có bằng chứng. Chọn nhanh từ turn/KB hoặc nhập UUID nguồn.
              </p>
            )}

            <div className="grid gap-2 sm:grid-cols-12">
              <div className="sm:col-span-4">
                <Select
                  value={newKind}
                  onChange={(event) => {
                    setNewKind(event.target.value as SotEvidenceKind);
                    setNewSourceId("");
                    setNewLabel("");
                  }}
                >
                  <option value="MAIN_TURN">MAIN_TURN</option>
                  <option value="KB_ITEM">KB_ITEM</option>
                  <option value="SUB_BRANCH_TURN">SUB_BRANCH_TURN</option>
                </Select>
              </div>
              <div className="sm:col-span-8">
                {newKind === "MAIN_TURN" && stageTurns.length > 0 ? (
                  <Select
                    value={newSourceId}
                    onChange={(event) => {
                      const id = event.target.value;
                      setNewSourceId(id);
                      const found = stageTurns.find((t) => t.id === id);
                      if (found && !newLabel) {
                        setNewLabel(`Turn #${found.sequenceNo}`);
                      }
                    }}
                  >
                    <option value="">-- Chọn Main Turn hoặc nhập UUID --</option>
                    {stageTurns.map((t) => (
                      <option key={t.id} value={t.id}>
                        Turn #{t.sequenceNo} ({t.id.slice(0, 8)})
                      </option>
                    ))}
                  </Select>
                ) : newKind === "KB_ITEM" && kbItems.length > 0 ? (
                  <Select
                    value={newSourceId}
                    onChange={(event) => {
                      const id = event.target.value;
                      setNewSourceId(id);
                      const found = kbItems.find((item) => item.id === id);
                      if (found && !newLabel) {
                        setNewLabel(
                          found.title?.trim() || `KB ${found.id.slice(0, 8)}`,
                        );
                      }
                    }}
                  >
                    <option value="">-- Chọn KB Item hoặc nhập UUID --</option>
                    {kbItems.map((item) => (
                      <option key={item.id} value={item.id}>
                        {item.title?.trim() || item.id.slice(0, 8)}
                      </option>
                    ))}
                  </Select>
                ) : (
                  <Input
                    value={newSourceId}
                    onChange={(event) => setNewSourceId(event.target.value)}
                    placeholder="UUID nguồn bằng chứng"
                  />
                )}
              </div>
            </div>

            <div className="flex flex-wrap gap-2">
              <Input
                value={newSourceId}
                onChange={(event) => setNewSourceId(event.target.value)}
                placeholder="UUID nguồn (có thể dán trực tiếp)"
                className="min-w-44 flex-1 font-mono text-xs"
              />
              <Input
                value={newLabel}
                onChange={(event) => setNewLabel(event.target.value)}
                placeholder="Nhãn hiển thị (tùy chọn)"
                className="min-w-36 flex-1 text-xs"
              />
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={addEvidence}
              >
                <Plus size={14} />
                Thêm bằng chứng
              </Button>
            </div>
          </div>

          <label className="flex cursor-pointer items-start gap-2.5 rounded-xl border border-border p-3 text-xs">
            <input
              type="checkbox"
              checked={userConfirmed}
              onChange={(event) => setUserConfirmed(event.target.checked)}
              className="mt-0.5 h-4 w-4 accent-primary"
            />
            <span>
              Tôi xác nhận nội dung trên là quyết định chính thức (Source of
              Truth) của dự án và có đầy đủ bằng chứng xác thực.
            </span>
          </label>
        </DialogBody>
        <DialogFooter>
          <Button
            type="button"
            variant="outline"
            onClick={() => onOpenChange(false)}
            disabled={isSubmitting}
          >
            Hủy
          </Button>
          <Button type="submit" disabled={isSubmitting}>
            <CheckCircle2 size={14} />
            {isSubmitting
              ? "Đang lưu..."
              : supersededDecision || mode === "supersede"
                ? "Xác nhận Supersede"
                : "Xác nhận tạo SoT"}
          </Button>
        </DialogFooter>
      </form>
    </Dialog>
  );
}

export function SotPanel({
  userId,
  projectId,
  stageTurns = [],
  kbItems = [],
}: SotPanelProps) {
  const { toast } = useToast();
  const openDualPane = useWorkspaceUi((state) => state.openDualPane);
  const autoCommitSot = useWorkspaceUi((state) => state.autoCommitSot);
  const setAutoCommitSot = useWorkspaceUi((state) => state.setAutoCommitSot);
  const hydrateAutoCommitSot = useWorkspaceUi(
    (state) => state.hydrateAutoCommitSot,
  );

  useEffect(() => {
    hydrateAutoCommitSot();
  }, [hydrateAutoCommitSot]);

  const [includeHistorical, setIncludeHistorical] = useState(false);
  const [formOpen, setFormOpen] = useState(false);
  const [supersededTarget, setSupersededTarget] =
    useState<SotDecisionView | null>(null);
  const [revokeTarget, setRevokeTarget] = useState<SotDecisionView | null>(
    null,
  );
  const revokeIdempotencyRef = useRef<{
    decisionId: string;
    key: string;
  } | null>(null);

  const {
    data: sotList,
    isLoading,
    error,
  } = useSotDecisions(userId, projectId, includeHistorical);

  const createMutation = useCreateSotDecision(userId, projectId);
  const supersedeMutation = useSupersedeSotDecision(userId, projectId);
  const revokeMutation = useRevokeSotDecision(userId, projectId);

  const decisions = sotList?.items ?? [];

  const handleOpenRevoke = (decision: SotDecisionView) => {
    if (revokeIdempotencyRef.current?.decisionId !== decision.id) {
      revokeIdempotencyRef.current = {
        decisionId: decision.id,
        key: createIdempotencyKey(),
      };
    }
    setRevokeTarget(decision);
  };

  return (
    <div className="space-y-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex flex-wrap items-center gap-3">
          <label className="flex items-center gap-2 text-xs text-muted-foreground">
            <Switch
              checked={includeHistorical}
              onCheckedChange={setIncludeHistorical}
            />
            <span>Hiện lịch sử (Superseded/Revoked)</span>
          </label>
          <label className="flex items-center gap-2 text-xs text-muted-foreground">
            <Switch
              checked={autoCommitSot}
              onCheckedChange={setAutoCommitSot}
            />
            <span>Tự động chốt SoT</span>
          </label>
        </div>

        <Button
          size="sm"
          onClick={() => {
            setSupersededTarget(null);
            setFormOpen(true);
          }}
        >
          <Plus size={14} />
          Tạo SoT
        </Button>
      </div>
      {autoCommitSot ? (
        <p className="text-[11px] text-muted-foreground">
          Đề xuất SoT rõ ràng từ lượt chat mới sẽ tự lưu và có nút Hoàn tác.
        </p>
      ) : null}

      {isLoading ? (
        <div className="space-y-2.5">
          <Skeleton className="h-28 w-full rounded-xl" />
          <Skeleton className="h-28 w-full rounded-xl" />
        </div>
      ) : error ? (
        <AlertBanner
          variant="destructive"
          title="Không thể tải Source of Truth"
          description={getApiErrorMessage(error)}
        />
      ) : decisions.length === 0 ? (
        <EmptyState
          icon={<ShieldCheck size={20} />}
          title="Chưa có quyết định SoT"
          description="Khóa các quyết định quan trọng kèm bằng chứng để AI luôn tuân thủ làm chân lý dự án."
        />
      ) : (
        <div className="space-y-3">
          {decisions.map((decision) => (
            <div
              key={decision.id}
              className="space-y-2 rounded-xl border border-border bg-surface p-3 text-xs"
            >
              <div className="flex flex-wrap items-start justify-between gap-2">
                <div className="min-w-0 flex-1 space-y-1">
                  <div className="flex flex-wrap items-center gap-1.5">
                    <Badge variant={getSotStatusVariant(decision.status)}>
                      {decision.status}
                    </Badge>
                    <Badge
                      variant={
                        decision.evidenceStatus === "AVAILABLE"
                          ? "success"
                          : "warning"
                      }
                    >
                      Evidence: {decision.evidenceStatus}
                    </Badge>
                    <span className="font-mono text-[10px] text-muted-foreground">
                      rev.{decision.sourceRevision}
                    </span>
                  </div>
                  <h4 className="text-sm font-semibold text-foreground">
                    {decision.title}
                  </h4>
                  <p className="text-[11px] text-muted-foreground">
                    Phạm vi: {decision.scopeDescription}
                  </p>
                </div>
              </div>

              <p className="whitespace-pre-wrap leading-relaxed text-foreground">
                {decision.decisionContent}
              </p>

              {decision.rationale ? (
                <p className="rounded-lg bg-muted/40 px-2.5 py-1.5 text-[11px] text-muted-foreground">
                  <span className="font-semibold text-foreground">Lý do:</span>{" "}
                  {decision.rationale}
                </p>
              ) : null}

              {decision.evidences.length > 0 ? (
                <div className="flex flex-wrap gap-1.5 pt-1">
                  {decision.evidences.map((ev) => (
                    <button
                      key={ev.id}
                      type="button"
                      onClick={() =>
                        openDualPane(ev.evidenceKind, ev.evidenceSourceId)
                      }
                      className="inline-flex cursor-pointer items-center gap-1 rounded-full border border-border bg-muted/40 px-2.5 py-0.5 text-[11px] hover:border-primary/50 hover:bg-primary/5"
                    >
                      <span className="font-mono text-[10px] text-muted-foreground">
                        {ev.evidenceKind}
                      </span>
                      <span className="max-w-28 truncate font-medium">
                        {ev.displayLabel ?? ev.evidenceSourceId.slice(0, 8)}
                      </span>
                      {ev.evidenceStatus === "UNAVAILABLE" ? (
                        <span className="text-red-600">(Mất nguồn)</span>
                      ) : (
                        <ExternalLink size={10} className="text-primary" />
                      )}
                    </button>
                  ))}
                </div>
              ) : null}

              <div className="flex flex-wrap items-center justify-between gap-2 border-t border-border pt-2">
                <span className="text-[11px] text-muted-foreground">
                  {new Date(decision.confirmedAt).toLocaleString("vi-VN")}
                </span>
                <div className="flex flex-wrap items-center gap-1.5">
                  {decision.status !== "REVOKED" ? (
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      onClick={() => openDualPane("SOT_RECORD", decision.id)}
                    >
                      <ExternalLink size={12} />
                      Dual-Pane
                    </Button>
                  ) : null}
                  {decision.status === "ACTIVE" ? (
                    <>
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        onClick={() => {
                          setSupersededTarget(decision);
                          setFormOpen(true);
                        }}
                      >
                        <RefreshCw size={12} />
                        Supersede
                      </Button>
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        onClick={() => handleOpenRevoke(decision)}
                      >
                        <Ban size={12} />
                        Revoke
                      </Button>
                    </>
                  ) : null}
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      <SotFormDialog
        key={`${supersededTarget?.id ?? "new-sot"}-${String(formOpen)}`}
        open={formOpen}
        onOpenChange={setFormOpen}
        supersededDecision={supersededTarget}
        stageTurns={stageTurns}
        kbItems={kbItems}
        isSubmitting={createMutation.isPending || supersedeMutation.isPending}
        onSubmit={(values, idempotencyKey) => {
          if (supersededTarget) {
            supersedeMutation.mutate(
              {
                decisionId: supersededTarget.id,
                input: values,
                idempotencyKey,
              },
              {
                onSuccess: () => {
                  setFormOpen(false);
                  toast({
                    title: "Đã thay thế quyết định SoT",
                    variant: "success",
                  });
                },
                onError: (err) => {
                  toast({
                    title: "Không thể Supersede SoT",
                    description: getApiErrorMessage(err),
                    variant: "destructive",
                  });
                },
              },
            );
          } else {
            createMutation.mutate(
              { input: values, idempotencyKey },
              {
                onSuccess: () => {
                  setFormOpen(false);
                  toast({
                    title: "Đã tạo quyết định SoT mới",
                    variant: "success",
                  });
                },
                onError: (err) => {
                  toast({
                    title: "Không thể tạo SoT",
                    description: getApiErrorMessage(err),
                    variant: "destructive",
                  });
                },
              },
            );
          }
        }}
      />

      <Dialog
        open={Boolean(revokeTarget)}
        onOpenChange={(nextOpen) => {
          if (!nextOpen) setRevokeTarget(null);
        }}
      >
        <DialogHeader>
          <DialogTitle>Thu hồi quyết định Source of Truth</DialogTitle>
          <DialogDescription>
            Quyết định &ldquo;{revokeTarget?.title}&rdquo; sẽ chuyển sang trạng
            thái <strong>REVOKED</strong> và không còn được đưa vào ngữ cảnh AI.
          </DialogDescription>
        </DialogHeader>
        <DialogFooter>
          <Button
            type="button"
            variant="outline"
            onClick={() => setRevokeTarget(null)}
            disabled={revokeMutation.isPending}
          >
            Hủy
          </Button>
          <Button
            type="button"
            variant="destructive"
            disabled={revokeMutation.isPending || !revokeTarget}
            onClick={() => {
              if (!revokeTarget) return;
              const key =
                revokeIdempotencyRef.current?.decisionId === revokeTarget.id
                  ? revokeIdempotencyRef.current.key
                  : createIdempotencyKey();
              revokeMutation.mutate(
                { decisionId: revokeTarget.id, idempotencyKey: key },
                {
                  onSuccess: () => {
                    revokeIdempotencyRef.current = null;
                    setRevokeTarget(null);
                    toast({
                      title: "Đã thu hồi quyết định SoT",
                      variant: "success",
                    });
                  },
                  onError: (err) => {
                    toast({
                      title: "Không thể thu hồi SoT",
                      description: getApiErrorMessage(err),
                      variant: "destructive",
                    });
                  },
                },
              );
            }}
          >
            {revokeMutation.isPending ? "Đang thu hồi..." : "Xác nhận Revoke"}
          </Button>
        </DialogFooter>
      </Dialog>
    </div>
  );
}
