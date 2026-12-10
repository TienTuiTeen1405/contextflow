import { fireEvent, render, screen, within } from "@testing-library/react";
import { expect, test, vi } from "vitest";
import type { Turn } from "@/modules/workspace/api/chat.api";
import { StageChatPanel } from "@/modules/workspace/components/stage-chat-panel";
import { TurnTimelineRail } from "@/modules/workspace/components/turn-timeline-rail";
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
    createdAt: "2026-12-09T09:48:00Z",
  };
}

test("TurnTimelineRail renders dots, shows clean hover preview, and jumps on click", () => {
  const onSelectTurn = vi.fn();
  const empty = render(
    <TurnTimelineRail turns={[]} onSelectTurn={onSelectTurn} />,
  );
  expect(
    empty.queryByRole("navigation", {
      name: "Điều hướng nhanh các lượt chat",
    }),
  ).toBeNull();
  empty.unmount();

  const turns = [
    makeTurn(
      "t1",
      1,
      "Chọn database MySQL cho dự án",
      "**MySQL** là lựa chọn phù hợp.\n```sot-suggestion\n{\"title\":\"DB\"}\n```",
    ),
    makeTurn("t2", 2, "Chuyển sang PostgreSQL nhé", "Đã ghi nhận PostgreSQL."),
  ];

  render(
    <TurnTimelineRail
      turns={turns}
      activeTurnId="t2"
      onSelectTurn={onSelectTurn}
    />,
  );

  const nav = screen.getByRole("navigation", {
    name: "Điều hướng nhanh các lượt chat",
  });
  const dotButtons = within(nav).getAllByRole("button");
  expect(dotButtons).toHaveLength(2);
  expect(dotButtons[1].getAttribute("aria-current")).toBe("step");
  expect(within(nav).queryByRole("tooltip")).toBeNull();

  fireEvent.mouseEnter(dotButtons[0]);
  const tooltip = within(nav).getByRole("tooltip");
  expect(tooltip.textContent).toContain("Chọn database MySQL cho dự án");
  expect(tooltip.textContent).toContain("MySQL là lựa chọn phù hợp.");
  expect(tooltip.textContent).not.toContain("sot-suggestion");
  expect(tooltip.textContent).toContain("1 / 2 · Turn #1");

  fireEvent.click(dotButtons[0]);
  expect(onSelectTurn).toHaveBeenCalledWith("t1");

  fireEvent.mouseLeave(nav);
  expect(within(nav).queryByRole("tooltip")).toBeNull();
});

test("StageChatPanel scrolls to the selected turn when clicking a TurnTimelineRail dot", async () => {
  const turns = [
    makeTurn("turn-1", 1, "Câu hỏi đầu tiên", "Trả lời đầu tiên"),
    makeTurn("turn-2", 2, "Câu hỏi thứ hai", "Trả lời thứ hai"),
  ];
  const scrollIntoViewMock = vi.fn();
  Element.prototype.scrollIntoView = scrollIntoViewMock;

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

  const nav = await screen.findByRole("navigation", {
    name: "Điều hướng nhanh các lượt chat",
  });
  const dots = within(nav).getAllByRole("button");
  scrollIntoViewMock.mockClear();

  fireEvent.mouseEnter(dots[0]);
  expect(within(nav).getByRole("tooltip").textContent).toContain(
    "Câu hỏi đầu tiên",
  );

  fireEvent.click(dots[0]);
  expect(scrollIntoViewMock).toHaveBeenCalledWith({
    behavior: "smooth",
    block: "start",
  });
});
