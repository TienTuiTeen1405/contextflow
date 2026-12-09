"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useCallback, useEffect, useRef, useState } from "react";
import {
  createIdempotencyKey,
  getApiErrorMessage,
  hasApiErrorCode,
  isApiError,
} from "@/lib/api/client";
import type { PublicSseEvent } from "@/lib/api/events";
import { queryKeys } from "@/lib/api/query-keys";
import { streamChatEvents } from "@/lib/api/sse";
import {
  CURRENT_DISCLOSURE_VERSION,
  useAcknowledgePrivacy,
  useCredentialStatus,
} from "@/modules/account";
import {
  cancelChatRequest,
  createChatRequest,
  getChatRequestStatus,
  type ChatInput,
  type ContentBlock,
  type EventCompleted,
  type EventDegraded,
  type EventStarted,
  type MainReference,
  type QuoteInput,
} from "../api/chat.api";

export interface ChatSendPayload {
  text: string;
  quotes?: QuoteInput[];
  mainReferences?: MainReference[];
}

export type ChatStreamStatus =
  | "idle"
  | "submitting"
  | "streaming"
  | "cancelling"
  | "completed"
  | "failed"
  | "cancelled";

export type ChatRecoveryAction = "reconnect" | "sync" | "retry_send" | null;

export interface DisclosurePromptState {
  open: boolean;
  mixedTierWarning: boolean;
  disclosureVersion: string;
}

export interface ChatStreamState {
  status: ChatStreamStatus;
  requestId: string | null;
  pendingUserText: string | null;
  streamingText: string;
  degradedEvent: EventDegraded | null;
  startedMeta: EventStarted | null;
  completedMeta: EventCompleted | null;
  errorMessage: string | null;
  syncNotice: string | null;
  recoveryAction: ChatRecoveryAction;
  retryable: boolean;
  retryAfterSeconds: number | null;
  cancelReason: string | null;
  disclosurePrompt: DisclosurePromptState;
}

const INITIAL_STREAM_STATE: ChatStreamState = {
  status: "idle",
  requestId: null,
  pendingUserText: null,
  streamingText: "",
  degradedEvent: null,
  startedMeta: null,
  completedMeta: null,
  errorMessage: null,
  syncNotice: null,
  recoveryAction: null,
  retryable: false,
  retryAfterSeconds: null,
  cancelReason: null,
  disclosurePrompt: {
    open: false,
    mixedTierWarning: false,
    disclosureVersion: CURRENT_DISCLOSURE_VERSION,
  },
};

const MAX_AUTO_RECONNECTS = 2;
const RECONNECT_BACKOFF_MS = [1000, 2000] as const;

export interface UseChatStreamOptions {
  userId: string;
  projectId: string;
  conversationId: string;
  stageId: string;
  subBranchId?: string;
}

function isAbortError(error: unknown): boolean {
  return error instanceof DOMException && error.name === "AbortError";
}

function waitWithSignal(ms: number, signal: AbortSignal): Promise<boolean> {
  if (signal.aborted) return Promise.resolve(false);
  return new Promise((resolve) => {
    const timer = setTimeout(() => {
      signal.removeEventListener("abort", onAbort);
      resolve(true);
    }, ms);
    const onAbort = () => {
      clearTimeout(timer);
      resolve(false);
    };
    signal.addEventListener("abort", onAbort, { once: true });
  });
}

export function useChatStream({
  userId,
  projectId,
  conversationId,
  stageId,
  subBranchId,
}: UseChatStreamOptions) {
  const queryClient = useQueryClient();
  const [state, setState] = useState<ChatStreamState>(INITIAL_STREAM_STATE);

  const credentialQuery = useCredentialStatus(userId);
  const acknowledgePrivacyMutation = useAcknowledgePrivacy(userId);

  const draftPayloadRef = useRef<{
    signature: string;
    payload: {
      text: string;
      quotes: QuoteInput[];
      mainReferences: MainReference[];
    };
    idempotencyKey: string;
  } | null>(null);
  const lastEventIdRef = useRef<string | null>(null);
  const abortControllerRef = useRef<AbortController | null>(null);

  const invalidateStageQueries = useCallback(() => {
    void queryClient.invalidateQueries({
      queryKey: subBranchId
        ? queryKeys.branchTurns(userId, projectId, conversationId, subBranchId)
        : ["user", userId, "project", projectId, "stage", stageId, "turns"],
    });
    void queryClient.invalidateQueries({
      queryKey: queryKeys.contextIndicator(
        userId,
        projectId,
        stageId,
        conversationId,
        subBranchId,
      ),
    });
    void queryClient.invalidateQueries({
      queryKey: ["user", userId, "usage-summary"],
    });
  }, [conversationId, projectId, queryClient, stageId, subBranchId, userId]);

  useEffect(() => {
    return () => {
      abortControllerRef.current?.abort();
    };
  }, []);

  const resetTransientState = useCallback(() => {
    abortControllerRef.current?.abort();
    abortControllerRef.current = null;
    lastEventIdRef.current = null;
    setState(INITIAL_STREAM_STATE);
  }, []);

  const syncRequestStatus = useCallback(
    async (requestId: string): Promise<void> => {
      try {
        const reqStatus = await getChatRequestStatus(requestId);
        invalidateStageQueries();

        if (reqStatus.status === "COMPLETED") {
          draftPayloadRef.current = null;
          setState((prev) => ({
            ...prev,
            status: "completed",
            errorMessage: null,
            syncNotice: null,
            recoveryAction: null,
          }));
          return;
        }

        if (reqStatus.status === "CANCELLED") {
          setState((prev) => ({
            ...prev,
            status: "cancelled",
            cancelReason: "USER_CANCELLED",
            errorMessage: null,
            syncNotice: null,
            recoveryAction: null,
          }));
          return;
        }

        if (reqStatus.status === "FAILED") {
          setState((prev) => ({
            ...prev,
            status: "failed",
            syncNotice: null,
            errorMessage: reqStatus.errorCode
              ? `Yêu cầu thất bại (${reqStatus.errorCode}).`
              : "Yêu cầu xử lý thất bại trên máy chủ.",
            recoveryAction: "retry_send",
            retryable: true,
          }));
          return;
        }

        setState((prev) => ({
          ...prev,
          status: "failed",
          errorMessage: null,
          syncNotice:
            "Con trỏ SSE đã hết hạn (410), nhưng yêu cầu vẫn đang được xử lý trên máy chủ. Nhấn Đồng bộ trạng thái để kiểm tra lại.",
          recoveryAction: "sync",
          retryable: true,
        }));
      } catch (error) {
        setState((prev) => ({
          ...prev,
          status: "failed",
          errorMessage: getApiErrorMessage(error),
          recoveryAction: "sync",
          retryable: true,
        }));
      }
    },
    [invalidateStageQueries],
  );

  const openEventStream = useCallback(
    async (requestId: string) => {
      abortControllerRef.current?.abort();
      const controller = new AbortController();
      abortControllerRef.current = controller;

      let terminalReceived = false;

      const handleEvent = (event: PublicSseEvent) => {
        if (event.id) {
          lastEventIdRef.current = event.id;
        }

        switch (event.event) {
          case "request.accepted": {
            setState((prev) => ({
              ...prev,
              status: "streaming",
              errorMessage: null,
              syncNotice: null,
              recoveryAction: null,
            }));
            break;
          }
          case "retrieval.degraded": {
            setState((prev) => ({
              ...prev,
              degradedEvent: event.data,
            }));
            break;
          }
          case "assistant.started": {
            setState((prev) => ({
              ...prev,
              startedMeta: event.data,
            }));
            break;
          }
          case "assistant.delta": {
            setState((prev) => ({
              ...prev,
              status: "streaming",
              streamingText: `${prev.streamingText}${event.data.text}`,
            }));
            break;
          }
          case "assistant.completed": {
            terminalReceived = true;
            draftPayloadRef.current = null;
            setState((prev) => ({
              ...prev,
              status: "completed",
              completedMeta: event.data,
              errorMessage: null,
              syncNotice: null,
              recoveryAction: null,
            }));
            invalidateStageQueries();
            break;
          }
          case "request.failed": {
            terminalReceived = true;
            setState((prev) => ({
              ...prev,
              status: "failed",
              errorMessage: event.data.message,
              recoveryAction: event.data.retryable ? "retry_send" : null,
              retryable: event.data.retryable,
              retryAfterSeconds: event.data.retryAfterSeconds,
            }));
            break;
          }
          case "request.cancelled": {
            terminalReceived = true;
            setState((prev) => ({
              ...prev,
              status: "cancelled",
              cancelReason: event.data.reason,
              errorMessage: null,
              syncNotice: null,
              recoveryAction: null,
            }));
            invalidateStageQueries();
            break;
          }
        }
      };

      for (let attempt = 0; attempt <= MAX_AUTO_RECONNECTS; attempt += 1) {
        if (controller.signal.aborted) return;

        let streamError: unknown = null;

        try {
          await streamChatEvents({
            requestId,
            lastEventId: lastEventIdRef.current,
            signal: controller.signal,
            onEvent: handleEvent,
          });
        } catch (error) {
          streamError = error;
        }

        if (terminalReceived || controller.signal.aborted) {
          return;
        }

        if (streamError && isAbortError(streamError)) {
          return;
        }

        if (
          streamError &&
          isApiError(streamError) &&
          streamError.status === 410 &&
          hasApiErrorCode(streamError, "SSE_CURSOR_EXPIRED")
        ) {
          await syncRequestStatus(requestId);
          return;
        }

        if (attempt < MAX_AUTO_RECONNECTS) {
          const delayMs =
            RECONNECT_BACKOFF_MS[attempt] ??
            RECONNECT_BACKOFF_MS[RECONNECT_BACKOFF_MS.length - 1];
          const shouldContinue = await waitWithSignal(
            delayMs,
            controller.signal,
          );
          if (!shouldContinue) return;
          continue;
        }

        setState((prev) => ({
          ...prev,
          status: "failed",
          errorMessage: streamError
            ? getApiErrorMessage(streamError)
            : "Luồng SSE đã đóng trước khi nhận trạng thái kết thúc.",
          recoveryAction: "reconnect",
          retryable: true,
        }));
      }
    },
    [invalidateStageQueries, syncRequestStatus],
  );

  const sendMessage = useCallback(
    async (rawPayload: string | ChatSendPayload): Promise<boolean> => {
      const normalizedInput =
        typeof rawPayload === "string"
          ? { text: rawPayload, quotes: [], mainReferences: [] }
          : {
              text: rawPayload.text,
              quotes: rawPayload.quotes ?? [],
              mainReferences: rawPayload.mainReferences ?? [],
            };

      const text = normalizedInput.text.trim();
      if (!text) return false;

      const normalizedPayload = {
        text,
        quotes: normalizedInput.quotes,
        mainReferences: normalizedInput.mainReferences,
      };
      const signature = JSON.stringify(normalizedPayload);

      if (
        !draftPayloadRef.current ||
        draftPayloadRef.current.signature !== signature
      ) {
        draftPayloadRef.current = {
          signature,
          payload: normalizedPayload,
          idempotencyKey: createIdempotencyKey(),
        };
      }

      const { idempotencyKey } = draftPayloadRef.current;

      const userContentBlocks: ContentBlock[] = [
        ...normalizedPayload.quotes.map((quote) => ({
          type: "QUOTE_REF" as const,
          quoteRefId: quote.quoteRefId,
        })),
        { type: "TEXT" as const, text },
      ];

      const input: ChatInput = {
        projectId,
        conversationId,
        mainStageId: stageId,
        subBranchId: subBranchId ?? null,
        userContentBlocks,
        quotes: normalizedPayload.quotes,
        mainReferences: normalizedPayload.mainReferences,
      };

      lastEventIdRef.current = null;
      setState({
        ...INITIAL_STREAM_STATE,
        status: "submitting",
        pendingUserText: text,
      });

      try {
        const accepted = await createChatRequest(input, idempotencyKey);
        setState((prev) => ({
          ...prev,
          status: "streaming",
          requestId: accepted.requestId,
          errorMessage: null,
          syncNotice: null,
          recoveryAction: null,
        }));
        void openEventStream(accepted.requestId);
        return true;
      } catch (error) {
        if (
          isApiError(error) &&
          error.status === 422 &&
          hasApiErrorCode(error, "DISCLOSURE_REQUIRED")
        ) {
          const details = error.body.details ?? {};
          const disclosureVersion =
            typeof details.disclosureVersion === "string"
              ? details.disclosureVersion
              : CURRENT_DISCLOSURE_VERSION;
          const mixedTierWarning = Boolean(details.mixedTierWarning);

          setState((prev) => ({
            ...prev,
            status: "failed",
            errorMessage: getApiErrorMessage(error),
            recoveryAction: "retry_send",
            retryable: true,
            disclosurePrompt: {
              open: true,
              mixedTierWarning,
              disclosureVersion,
            },
          }));
          return false;
        }

        setState((prev) => ({
          ...prev,
          status: "failed",
          errorMessage: getApiErrorMessage(error),
          recoveryAction: "retry_send",
          retryable: true,
        }));
        return false;
      }
    },
    [conversationId, openEventStream, projectId, stageId, subBranchId],
  );

  const cancelActiveRequest = useCallback(async () => {
    const requestId = state.requestId;
    if (!requestId) return;

    setState((prev) => ({
      ...prev,
      status: "cancelling",
    }));

    try {
      const result = await cancelChatRequest(requestId);
      if (result.status === "CANCELLED" || result.alreadyTerminal) {
        abortControllerRef.current?.abort();
        setState((prev) => ({
          ...prev,
          status: result.status === "COMPLETED" ? "completed" : "cancelled",
          cancelReason:
            result.status === "CANCELLED"
              ? "USER_CANCELLED"
              : prev.cancelReason,
          errorMessage: null,
          syncNotice: null,
          recoveryAction: null,
        }));
        invalidateStageQueries();
      }
    } catch (error) {
      setState((prev) => ({
        ...prev,
        status: "failed",
        errorMessage: getApiErrorMessage(error),
        recoveryAction: "sync",
      }));
    }
  }, [invalidateStageQueries, state.requestId]);

  const reconnectStream = useCallback(() => {
    if (!state.requestId) return;
    setState((prev) => ({
      ...prev,
      status: "streaming",
      errorMessage: null,
      syncNotice: null,
      recoveryAction: null,
    }));
    void openEventStream(state.requestId);
  }, [openEventStream, state.requestId]);

  const syncActiveRequestStatus = useCallback(() => {
    if (!state.requestId) return;
    void syncRequestStatus(state.requestId);
  }, [state.requestId, syncRequestStatus]);

  const retryLastSend = useCallback(async (): Promise<boolean> => {
    const draft = draftPayloadRef.current;
    if (!draft) return false;
    return sendMessage(draft.payload);
  }, [sendMessage]);

  const setDisclosureModalOpen = useCallback((open: boolean) => {
    setState((prev) => ({
      ...prev,
      disclosurePrompt: {
        ...prev.disclosurePrompt,
        open,
      },
    }));
  }, []);

  const confirmDisclosureAndRetry = useCallback(
    async (disclosureVersion: string): Promise<boolean> => {
      const cred =
        credentialQuery.data ?? (await credentialQuery.refetch()).data;

      if (!cred?.credentialId || cred.credentialVersion === undefined) {
        setState((prev) => ({
          ...prev,
          disclosurePrompt: {
            ...prev.disclosurePrompt,
            open: false,
          },
          errorMessage:
            "Không tìm thấy thông tin API key hợp lệ để xác nhận quyền riêng tư. Vui lòng vào Cài đặt > API Key (BYOK) để kiểm tra.",
          recoveryAction: null,
        }));
        return false;
      }

      try {
        await acknowledgePrivacyMutation.mutateAsync({
          credentialId: cred.credentialId,
          credentialVersion: cred.credentialVersion,
          disclosureVersion,
          scope: "WORKSPACE_OPERATION",
        });

        setState((prev) => ({
          ...prev,
          disclosurePrompt: {
            ...prev.disclosurePrompt,
            open: false,
          },
          errorMessage: null,
        }));

        const draft = draftPayloadRef.current;
        if (draft) {
          return sendMessage(draft.payload);
        }
        return true;
      } catch (error) {
        setState((prev) => ({
          ...prev,
          errorMessage: getApiErrorMessage(error),
        }));
        return false;
      }
    },
    [acknowledgePrivacyMutation, credentialQuery, sendMessage],
  );

  return {
    state,
    isAcknowledgingDisclosure: acknowledgePrivacyMutation.isPending,
    credentialDeclaredTier: credentialQuery.data?.declaredTier ?? null,
    sendMessage,
    cancelActiveRequest,
    reconnectStream,
    syncActiveRequestStatus,
    retryLastSend,
    setDisclosureModalOpen,
    confirmDisclosureAndRetry,
    resetTransientState,
  };
}
