import { fireEvent, screen, within } from "@testing-library/react";
import { beforeEach, expect, test, vi } from "vitest";
import type { Turn } from "@/modules/workspace/api/chat.api";
import { StageChatPanel } from "@/modules/workspace/components/stage-chat-panel";
import { renderWithQuery } from "./render-with-query";

function makeTurn(
  id: string,
  sequenceNo: number,
  userText: string,
  assistantText: string,
): Turn {
  return {
    id,
    projectId: "proj-1",
    conversationId: "conv-1",
    mainStageId: "stage-1",
    subBranchId: null,
    chapterId: null,
    sequenceNo,
    subBranchCount: 0,
    sourceRevision: 1,
    userContentBlocks: [{ type: "TEXT", text: userText }],
    quotes: [],
    mainReferences: [],
    assistantText,
    createdAt: "2026-12-10T07:30:00Z",
  };
}

function stubStageFetch(turns: Turn[]) {
  vi.stubGlobal(
    "fetch",
    vi.fn<typeof globalThis.fetch>().mockImplementation(async (input) => {
      const { pathname } = new URL(String(input));
      if (pathname.endsWith("/turns")) {
        return Response.json({ items: turns, hasMore: false });
      }
      if (pathname.endsWith("/credential")) {
        return Response.json({ status: "NONE" });
      }
      return Response.json({}, { status: 404 });
    }),
  );
}

beforeEach(() => {
  window.localStorage.clear();
});

test("pins and unpins turns, jumps from PinnedTurnsBar, highlights timeline, and persists in localStorage", async () => {
  const turns = [
    makeTurn("turn-1", 1, "Chốt dùng PostgreSQL nhé", "Đã ghi nhận PostgreSQL."),
    makeTurn("turn-2", 2, "Thiết kế bảng orders", "Dưới đây là DDL bảng orders."),
  ];
  const scrollIntoViewMock = vi.fn();
  Element.prototype.scrollIntoView = scrollIntoViewMock;
  stubStageFetch(turns);

  const view = renderWithQuery(
    <StageChatPanel
      userId="user-1"
      projectId="proj-1"
      conversationId="conv-1"
      stageId="stage-1"
      stageStatus="ACTIVE"
      projectStatus="ACTIVE"
      conversationStatus="ACTIVE"
      onSelectBranch={vi.fn()}
      onSelectStage={vi.fn()}
    />,
  );

  expect(screen.queryByRole("region", { name: "Tin nhắn đã ghim" })).toBeNull();

  const pinButtons = await screen.findAllByRole("button", { name: "Ghim" });
  expect(pinButtons).toHaveLength(2);

  fireEvent.click(pinButtons[0]);
  fireEvent.click(pinButtons[1]);

  const pinnedBar = within(
    screen.getByRole("region", { name: "Tin nhắn đã ghim" }),
  );
  expect(pinnedBar.getByText("Đã ghim (2)")).toBeTruthy();

  fireEvent.click(pinnedBar.getByRole("button", { name: "Xem tất cả" }));
  scrollIntoViewMock.mockClear();
  fireEvent.click(pinnedBar.getByText("Chốt dùng PostgreSQL nhé"));
  expect(scrollIntoViewMock).toHaveBeenCalledWith({
    behavior: "smooth",
    block: "start",
  });

  const nav = screen.getByRole("navigation", {
    name: "Điều hướng nhanh các lượt chat",
  });
  const dots = within(nav).getAllByRole("button");
  fireEvent.mouseEnter(dots[0]);
  expect(within(nav).getByRole("tooltip").textContent).toContain("Đã ghim");

  fireEvent.click(pinnedBar.getByRole("button", { name: "Xem tất cả" }));
  fireEvent.click(pinnedBar.getByRole("button", { name: "Bỏ ghim Turn #2" }));
  expect(pinnedBar.getByText("Đã ghim (1)")).toBeTruthy();

  view.unmount();

  renderWithQuery(
    <StageChatPanel
      userId="user-1"
      projectId="proj-1"
      conversationId="conv-1"
      stageId="stage-1"
      stageStatus="ACTIVE"
      projectStatus="ACTIVE"
      conversationStatus="ACTIVE"
      onSelectBranch={vi.fn()}
      onSelectStage={vi.fn()}
    />,
  );

  const persistedBar = within(
    await screen.findByRole("region", { name: "Tin nhắn đã ghim" }),
  );
  expect(persistedBar.getByText("Đã ghim (1)")).toBeTruthy();
  expect(persistedBar.getByText("Chốt dùng PostgreSQL nhé")).toBeTruthy();
});

test("keeps pinned turns isolated per stage/branch scope", async () => {
  const turns = [makeTurn("turn-1", 1, "Tin nhắn ở Stage 1", "Phản hồi Stage 1")];
  Element.prototype.scrollIntoView = vi.fn();
  stubStageFetch(turns);

  const stage1View = renderWithQuery(
    <StageChatPanel
      userId="user-1"
      projectId="proj-1"
      conversationId="conv-1"
      stageId="stage-1"
      stageStatus="ACTIVE"
      projectStatus="ACTIVE"
      conversationStatus="ACTIVE"
      onSelectBranch={vi.fn()}
      onSelectStage={vi.fn()}
    />,
  );

  fireEvent.click(await screen.findByRole("button", { name: "Ghim" }));
  expect(screen.getByRole("region", { name: "Tin nhắn đã ghim" })).toBeTruthy();
  stage1View.unmount();

  renderWithQuery(
    <StageChatPanel
      userId="user-1"
      projectId="proj-1"
      conversationId="conv-1"
      stageId="stage-2"
      stageStatus="ACTIVE"
      projectStatus="ACTIVE"
      conversationStatus="ACTIVE"
      onSelectBranch={vi.fn()}
      onSelectStage={vi.fn()}
    />,
  );

  await screen.findByRole("button", { name: "Ghim" });
  expect(screen.queryByRole("region", { name: "Tin nhắn đã ghim" })).toBeNull();
});
