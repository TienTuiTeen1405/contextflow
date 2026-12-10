"use client";

import { useRef } from "react";
import { createIdempotencyKey } from "./client";

export function useIdempotencyKey() {
  const attempt = useRef<{ signature: string; key: string } | null>(null);

  return {
    forRequest(operation: string, payload?: unknown) {
      const signature = JSON.stringify([operation, payload]);
      if (attempt.current?.signature !== signature) {
        attempt.current = { signature, key: createIdempotencyKey() };
      }
      return attempt.current.key;
    },
    clear() {
      attempt.current = null;
    },
  };
}
