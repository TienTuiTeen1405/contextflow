import { act, renderHook } from "@testing-library/react";
import { expect, test, vi } from "vitest";
import { useDeletionSessions } from "@/modules/workspace/hooks/use-deletion-sessions";

const ref = {
  sessionId: "session",
  conversationId: "conversation",
  stageId: "stage",
};

test("restores sessions on remount, replaces duplicate IDs, and persists removal", () => {
  const first = renderHook(() => useDeletionSessions("user", "project"));
  act(() => first.result.current.remember(ref));
  act(() => first.result.current.remember({ ...ref, stageId: "second-stage" }));
  first.unmount();

  const reloaded = renderHook(() => useDeletionSessions("user", "project"));
  expect(reloaded.result.current.sessions).toEqual([
    { ...ref, stageId: "second-stage" },
  ]);
  act(() => reloaded.result.current.forget(ref.sessionId));
  reloaded.unmount();
  expect(
    renderHook(() => useDeletionSessions("user", "project")).result.current
      .sessions,
  ).toEqual([]);
});

test("isolates storage by user and project and ignores malformed entries", () => {
  sessionStorage.setItem(
    "contextflow:deletion-sessions:alice:one",
    JSON.stringify([
      ref,
      null,
      { sessionId: "bad" },
      { ...ref, stageId: true },
    ]),
  );
  const { result, rerender } = renderHook(
    ({ user, project }) => useDeletionSessions(user, project),
    { initialProps: { user: "alice", project: "one" } },
  );
  expect(result.current.sessions).toEqual([ref]);
  rerender({ user: "alice", project: "two" });
  expect(result.current.sessions).toEqual([]);
  rerender({ user: "bob", project: "one" });
  expect(result.current.sessions).toEqual([]);
});

test("keeps the current workspace usable when session storage is blocked", () => {
  vi.spyOn(Storage.prototype, "setItem").mockImplementation(() => {
    throw new DOMException("Storage unavailable", "SecurityError");
  });
  const { result } = renderHook(() => useDeletionSessions("user", "project"));
  act(() => result.current.remember(ref));
  expect(result.current.sessions).toEqual([ref]);
  act(() => result.current.forget(ref.sessionId));
  expect(result.current.sessions).toEqual([]);
});
