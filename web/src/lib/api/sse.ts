import {
  ApiError,
  type ApiErrorBody,
  buildQueryString,
  getCoreApiBaseUrl,
} from "./client";
import {
  PUBLIC_SSE_EVENTS,
  type PublicEventName,
  type PublicSseEvent,
} from "./events";

export interface StreamChatEventsOptions {
  requestId: string;
  lastEventId?: string | null;
  cursor?: string | null;
  accessToken?: string;
  signal?: AbortSignal;
  onEvent: (event: PublicSseEvent) => void;
  onOpen?: () => void;
}

function isPublicEventName(value: string): value is PublicEventName {
  return Object.prototype.hasOwnProperty.call(PUBLIC_SSE_EVENTS, value);
}

interface FrameBuffer {
  id: string;
  event: string;
  dataLines: string[];
}

function flushFrame(
  frame: FrameBuffer,
  onEvent: (event: PublicSseEvent) => void,
): void {
  if (frame.dataLines.length === 0 || !frame.event) {
    frame.id = "";
    frame.event = "";
    frame.dataLines = [];
    return;
  }

  const eventName = frame.event;
  const rawData = frame.dataLines.join("\n");
  const eventId = frame.id;

  frame.id = "";
  frame.event = "";
  frame.dataLines = [];

  if (!isPublicEventName(eventName)) return;

  const parsed = JSON.parse(rawData) as unknown;
  onEvent({
    id: eventId,
    event: eventName,
    data: parsed,
  } as PublicSseEvent);
}

export async function streamChatEvents(
  options: StreamChatEventsOptions,
): Promise<void> {
  const {
    requestId,
    lastEventId,
    cursor,
    accessToken,
    signal,
    onEvent,
    onOpen,
  } = options;

  const query =
    !lastEventId && cursor ? buildQueryString({ cursor }) : "";
  const url = `${getCoreApiBaseUrl()}/api/v1/ai/requests/${encodeURIComponent(requestId)}/events${query}`;

  const headers = new Headers();
  headers.set("Accept", "text/event-stream");
  if (accessToken) {
    headers.set("Authorization", `Bearer ${accessToken}`);
  }
  if (lastEventId) {
    headers.set("Last-Event-ID", lastEventId);
  }

  const response = await fetch(url, {
    method: "GET",
    headers,
    cache: "no-store",
    signal,
  });

  if (!response.ok) {
    const payload = (await response.json().catch(() => null)) as {
      error?: ApiErrorBody;
    } | null;
    throw new ApiError(
      response.status,
      payload?.error ?? {
        code: "HTTP_ERROR",
        message: "Không thể mở luồng sự kiện AI.",
        retryable: response.status >= 500,
        correlationId: response.headers.get("X-Correlation-Id") ?? "",
      },
    );
  }

  if (!response.body) {
    throw new ApiError(500, {
      code: "HTTP_ERROR",
      message: "Phản hồi SSE không có nội dung.",
      retryable: true,
      correlationId: response.headers.get("X-Correlation-Id") ?? "",
    });
  }

  onOpen?.();

  const reader = response.body.getReader();
  const decoder = new TextDecoder("utf-8");
  let remainder = "";
  const frame: FrameBuffer = { id: "", event: "", dataLines: [] };

  const processLine = (rawLine: string) => {
    const line = rawLine.endsWith("\r") ? rawLine.slice(0, -1) : rawLine;
    if (line === "") {
      flushFrame(frame, onEvent);
      return;
    }
    if (line.startsWith(":")) {
      return;
    }
    const colonIdx = line.indexOf(":");
    const field = colonIdx === -1 ? line : line.slice(0, colonIdx);
    let value = colonIdx === -1 ? "" : line.slice(colonIdx + 1);
    if (value.startsWith(" ")) {
      value = value.slice(1);
    }

    if (field === "id") {
      frame.id = value;
    } else if (field === "event") {
      frame.event = value;
    } else if (field === "data") {
      frame.dataLines.push(value);
    }
  };

  try {
    while (true) {
      const { value, done } = await reader.read();
      if (done) break;
      remainder += decoder.decode(value, { stream: true });
      let newlineIdx = remainder.indexOf("\n");
      while (newlineIdx !== -1) {
        const line = remainder.slice(0, newlineIdx);
        remainder = remainder.slice(newlineIdx + 1);
        processLine(line);
        newlineIdx = remainder.indexOf("\n");
      }
    }

    remainder += decoder.decode();
    if (remainder.length > 0) {
      processLine(remainder);
    }
    flushFrame(frame, onEvent);
  } finally {
    reader.releaseLock();
  }
}
