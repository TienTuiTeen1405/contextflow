import { renderHook } from "@testing-library/react";
import { expect, test } from "vitest";
import { useIdempotencyKey } from "@/lib/api/use-idempotency-key";

test("reuses the key on retry across renders and rotates for a changed request", () => {
  const { result, rerender } = renderHook(useIdempotencyKey);
  const key = result.current.forRequest("execute", { id: "session" });
  rerender();
  expect(result.current.forRequest("execute", { id: "session" })).toBe(key);

  const changed = result.current.forRequest("execute", { id: "other" });
  expect(changed).not.toBe(key);
  expect(result.current.forRequest("cancel", { id: "other" })).not.toBe(
    changed,
  );
});

test("starts a fresh attempt after clear", () => {
  const { result } = renderHook(useIdempotencyKey);
  const key = result.current.forRequest("export");
  result.current.clear();
  expect(result.current.forRequest("export")).not.toBe(key);
});
