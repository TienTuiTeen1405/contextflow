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

test("docks 1 pinned turn on the left without scrolling chat, replaces on new pin, collapses, and persists", async () => {
  const turns = [
    makeTurn(
      "turn-1",
      1,
      "Chốt dùng PostgreSQL nhé",
      "**PostgreSQL** đã được chốt cho dự án.",
    ),
    makeTurn(
      "turn-2",
      2,
      "Thiết kế bảng orders",
      "Dưới đây là DDL chuẩn cho bảng **orders**.",
    ),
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

  expect(
    screen.queryByRole("complementary", { name: "Tin nhắn đã ghim" }),
  ).toBeNull();

  const pinButtons = await screen.findAllByRole("button", { name: "Ghim" });
  expect(pinButtons).toHaveLength(2);

  scrollIntoViewMock.mockClear();
  fireEvent.click(pinButtons[0]);

  const panel1 = within(
    screen.getByRole("complementary", { name: "Tin nhắn đã ghim" }),
  );
  expect(panel1.getByText("Turn #1")).toBeTruthy();
  expect(panel1.getByText("Chốt dùng PostgreSQL nhé")).toBeTruthy();
  expect(panel1.getByText(/đã được chốt cho dự án/)).toBeTruthy();
  expect(scrollIntoViewMock).not.toHaveBeenCalled();

  // Pinning Turn #2 replaces Turn #1 so only 1 turn is pinned at a time
  fireEvent.click(screen.getByRole("button", { name: "Ghim" }));
  const panel2 = within(
    screen.getByRole("complementary", { name: "Tin nhắn đã ghim" }),
  );
  expect(panel2.getByText("Turn #2")).toBeTruthy();
  expect(panel2.getByText("Thiết kế bảng orders")).toBeTruthy();
  expect(
    panel2.getByText(/Dưới đây là DDL chuẩn cho bảng/),
  ).toBeTruthy();
  expect(screen.getAllByRole("button", { name: "Bỏ ghim" })).toHaveLength(1);

  const nav = screen.getByRole("navigation", {
    name: "Điều hướng nhanh các lượt chat",
  });
  const dots = within(nav).getAllByRole("button");
  fireEvent.mouseEnter(dots[1]);
  expect(within(nav).getByRole("tooltip").textContent).toContain("Đã ghim");

  // Collapse and expand docked panel
  fireEvent.click(
    panel2.getByRole("button", { name: "Thu gọn tin nhắn đã ghim" }),
  );
  expect(panel2.queryByText("Thiết kế bảng orders")).toBeNull();
  fireEvent.click(
    panel2.getByRole("button", { name: "Mở tin nhắn đã ghim" }),
  );
  expect(panel2.getByText("Thiết kế bảng orders")).toBeTruthy();

  // Optional jump button scrolls chat to Turn #2
  fireEvent.click(panel2.getByRole("button", { name: "Đi tới Turn #2" }));
  expect(scrollIntoViewMock).toHaveBeenCalledWith({
    behavior: "smooth",
    block: "start",
  });

  // Persists across remount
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

  const persisted = within(
    await screen.findByRole("complementary", { name: "Tin nhắn đã ghim" }),
  );
  expect(persisted.getByText("Turn #2")).toBeTruthy();
  expect(persisted.getByText("Thiết kế bảng orders")).toBeTruthy();

  // Unpin removes the docked panel
  fireEvent.click(persisted.getByRole("button", { name: "Bỏ ghim Turn #2" }));
  expect(
    screen.queryByRole("complementary", { name: "Tin nhắn đã ghim" }),
  ).toBeNull();
});

test("keeps pinned turn isolated per stage/branch scope", async () => {
  const turns = [
    makeTurn("turn-1", 1, "Tin nhắn ở Stage 1", "Phản hồi Stage 1"),
  ];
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
  expect(
    screen.getByRole("complementary", { name: "Tin nhắn đã ghim" }),
  ).toBeTruthy();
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
  expect(
    screen.queryByRole("complementary", { name: "Tin nhắn đã ghim" }),
  ).toBeNull();
});
