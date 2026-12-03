"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useCallback, useEffect, useRef, useState } from "react";
import {
  createIdempotencyKey,
  getApiErrorMessage,
} from "@/lib/api/client";
import type { PublicSseEvent } from "@/lib/api/events";
import { queryKeys } from "@/lib/api/query-keys";
import { streamChatEvents } from "@/lib/api/sse";
import {
  createChatRequest,
  type ChatInput,
  type EventCompleted,
  type EventDegraded,
  type EventStarted,
} from "../api/chat.api";

export type ChatStreamStatus =
  | "idle"
  | "submitting"
  | "streaming"
  | "completed"
  | "failed"
  | "cancelled";

export interface ChatStreamState {
  status: ChatStreamStatus;
  requestId: string | null;
  pendingUserText: string | null;
  streamingText: string;
  degradedEvent: EventDegraded | null;
  startedMeta: EventStarted | null;
  completedMeta: EventCompleted | null;
  errorMessage: string | null;
  retryable: boolean;
  retryAfterSeconds: number | null;
  cancelReason: string | null;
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
  retryable: false,
  retryAfterSeconds: null,
  cancelReason: null,
};

export interface UseChatStreamOptions {
  userId: string;
  projectId: string;
  conversationId: string;
  stageId: string;
}

function isAbortError(error: unknown): boolean {
  return error instanceof DOMException && error.name === "AbortError";
}

export function useChatStream({
  userId,
  projectId,
  conversationId,
  stageId,
}: UseChatStreamOptions) {
  const queryClient = useQueryClient();
  const [state, setState] = useState<ChatStreamState>(INITIAL_STREAM_STATE);

  const draftPayloadRef = useRef<{
    text: string;
    idempotencyKey: string;
  } | null>(null);
  const lastEventIdRef = useRef<string | null>(null);
  const abortControllerRef = useRef<AbortController | null>(null);

  const invalidateStageQueries = useCallback(() => {
    void queryClient.invalidateQueries({
      queryKey: ["user", userId, "project", projectId, "stage", stageId, "turns"],
    });
    void queryClient.invalidateQueries({
      queryKey: queryKeys.contextIndicator(
        userId,
        projectId,
        stageId,
        conversationId,
      ),
    });
    void queryClient.invalidateQueries({
      queryKey: ["user", userId, "usage-summary"],
    });
  }, [conversationId, projectId, queryClient, stageId, userId]);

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
            }));
            invalidateStageQueries();
            break;
          }
        }
      };

      try {
        await streamChatEvents({
          requestId,
          lastEventId: lastEventIdRef.current,
          signal: controller.signal,
          onEvent: handleEvent,
        });

        if (!terminalReceived && !controller.signal.aborted) {
          setState((prev) => ({
            ...prev,
            status: "failed",
            errorMessage: "Luồng SSE đã đóng trước khi nhận trạng thái kết thúc.",
            retryable: true,
          }));
        }
      } catch (error) {
        if (isAbortError(error) || controller.signal.aborted) {
          return;
        }
        setState((prev) => ({
          ...prev,
          status: "failed",
          errorMessage: getApiErrorMessage(error),
          retryable: true,
        }));
      }
    },
    [invalidateStageQueries],
  );

  const sendMessage = useCallback(
    async (rawText: string): Promise<boolean> => {
      const text = rawText.trim();
      if (!text) return false;

      if (
        !draftPayloadRef.current ||
        draftPayloadRef.current.text !== text
      ) {
        draftPayloadRef.current = {
          text,
          idempotencyKey: createIdempotencyKey(),
        };
      }

      const { idempotencyKey } = draftPayloadRef.current;

      const input: ChatInput = {
        projectId,
        conversationId,
        mainStageId: stageId,
        subBranchId: null,
        userContentBlocks: [{ type: "TEXT", text }],
        quotes: [],
        mainReferences: [],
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
        }));
        void openEventStream(accepted.requestId);
        return true;
      } catch (error) {
        setState((prev) => ({
          ...prev,
          status: "failed",
          errorMessage: getApiErrorMessage(error),
          retryable: true,
        }));
        return false;
      }
    },
    [conversationId, openEventStream, projectId, stageId],
  );

  return {
    state,
    sendMessage,
    resetTransientState,
  };
}
