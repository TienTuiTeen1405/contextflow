import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { afterEach, expect, test, vi } from "vitest";
import type { SotDecisionView } from "@/modules/knowledge/api/sot.api";
import { SotPanel } from "@/modules/knowledge/components/sot-panel";
import { parseSotSuggestionFromReply } from "@/modules/knowledge/lib/sot-suggestion";
import type { Turn } from "@/modules/workspace/api/chat.api";
import { StageChatPanel } from "@/modules/workspace/components/stage-chat-panel";
import { useWorkspaceUi } from "@/store/workspace-ui.store";
import { renderWithQuery } from "./render-with-query";

const timestamp = "2026-12-09T10:00:00Z";

function makeDecision(
  overrides: Partial<SotDecisionView> & { id: string; title: string },
): SotDecisionView {
  return {
    projectId: "project-1",
    status: "ACTIVE",
    scopeDescription: "Backend / Database",
    decisionContent: "Dự án sử dụng MySQL làm cơ sở dữ liệu chính.",
    rationale: "Phù hợp hạ tầng triển khai hiện tại.",
    supersedesDecisionId: null,
    confirmedByUserId: "user-1",
    confirmedAt: timestamp,
    createdAt: timestamp,
    updatedAt: timestamp,
    sourceRevision: 1,
    evidenceStatus: "AVAILABLE",
    evidences: [
      {
        id: "ev-1",
        evidenceKind: "MAIN_TURN",
        evidenceSourceId: "11111111-1111-4111-8111-111111111111",
        displayLabel: "Turn #18",
        evidenceStatus: "AVAILABLE",
        createdAt: timestamp,
      },
    ],
    ...overrides,
  };
}

afterEach(() => {
  useWorkspaceUi.getState().resetWorkspaceUi();
  vi.unstubAllGlobals();
});

test("parseSotSuggestionFromReply strips legacy sot-suggestion blocks cleanly", () => {
  const reply = [
    "Đã ghi nhận lựa chọn **MySQL 8**.",
    "",
    "```sot-suggestion",
    JSON.stringify({
      action: "CREATE",
      title: "Cơ sở dữ liệu MySQL",
      scopeDescription: "Backend / Database",
      decisionContent: "Sử dụng MySQL 8.",
      rationale: "Ổn định.",
    }),
    "```",
  ].join("\n");

  const parsed = parseSotSuggestionFromReply(reply);
  expect(parsed.cleanMarkdown).toBe("Đã ghi nhận lựa chọn **MySQL 8**.");
  expect(parsed.suggestion?.title).toBe("Cơ sở dữ liệu MySQL");

  const streaming =
    "Đang trả lời.\n\n```sot-suggestion\n{\"action\":\"CREATE\"";
  const parsedStreaming = parseSotSuggestionFromReply(streaming);
  expect(parsedStreaming.cleanMarkdown).toBe("Đang trả lời.");
  expect(parsedStreaming.hasIncompleteSuggestionBlock).toBe(true);

  const leakedNotice = [
    "<source_conflict_notice>",
    "Knowledge Base entry kb_1 conflicts with turn_2.",
    "</source_conflict_notice>",
    "",
    "Dự án hiện tại đang học tiếng Anh.",
  ].join("\n");
  expect(parseSotSuggestionFromReply(leakedNotice).cleanMarkdown).toBe(
    "Dự án hiện tại đang học tiếng Anh.",
  );

  const streamingNotice =
    "Dự án hiện tại đang học tiếng Anh.\n<source_conflict_notice>\nkb_1";
  expect(parseSotSuggestionFromReply(streamingNotice).cleanMarkdown).toBe(
    "Dự án hiện tại đang học tiếng Anh.",
  );
});

test("StageChatPanel renders clean turns without manual SoT controls or raw suggestion JSON", async () => {
  vi.stubGlobal(
    "matchMedia",
    vi.fn(() => ({ matches: true })),
  );
  Element.prototype.scrollIntoView = vi.fn();

  const turn: Turn = {
    id: "11111111-1111-4111-8111-111111111111",
    projectId: "project-1",
    conversationId: "conv-1",
    mainStageId: "stage-1",
    subBranchId: null,
    chapterId: null,
    sequenceNo: 1,
    subBranchCount: 0,
    sourceRevision: 1,
    userContentBlocks: [{ type: "TEXT", text: "Chốt dùng MySQL nhé" }],
    quotes: [],
    mainReferences: [],
    assistantText: [
      "Đã ghi nhận lựa chọn **MySQL**.",
      "",
      "```sot-suggestion",
      JSON.stringify({
        action: "CREATE",
        title: "Cơ sở dữ liệu MySQL",
        scopeDescription: "Backend / Database",
        decisionContent: "Sử dụng MySQL làm cơ sở dữ liệu chính.",
        rationale: "Phù hợp đội ngũ.",
      }),
      "```",
    ].join("\n"),
    createdAt: timestamp,
  };

  vi.stubGlobal(
    "fetch",
    vi.fn<typeof globalThis.fetch>().mockImplementation(async (input) => {
      const { pathname } = new URL(String(input));
      if (pathname.endsWith("/credential")) return Response.json({ status: "NONE" });
      if (pathname.endsWith("/stages/stage-1/turns")) {
        return Response.json({ items: [turn], hasMore: false });
      }
      if (pathname.endsWith("/context-indicator")) {
        return Response.json({
          scope: "MAIN_STAGE",
          stageId: "stage-1",
          subBranchId: null,
          estimatedInputTokens: 120,
          softCapTokens: 32000,
          overBudget: false,
          rolloverSuggested: false,
          tier: "FREE",
          effectivePrivacyTier: "FREE",
          personalIntelligenceEnabled: true,
          projectIntelligenceEnabled: true,
          mandatoryRuleCount: 0,
          overridableRuleCount: 0,
          activeSkillCount: 0,
          sotDecisionCount: 0,
          kbCandidateCount: 0,
          historyTurnCount: 1,
          continuityTurnCount: 0,
          degradedComponents: [],
        });
      }
      return Response.json({ items: [] });
    }),
  );

  renderWithQuery(
    <StageChatPanel
      userId="user-1"
      projectId="project-1"
      conversationId="conv-1"
      stageId="stage-1"
      stageStatus="ACTIVE"
      projectStatus="ACTIVE"
      conversationStatus="ACTIVE"
      onSelectBranch={vi.fn()}
      onSelectStage={vi.fn()}
    />,
  );

  await screen.findByText(/Đã ghi nhận lựa chọn/i);
  expect(screen.queryByText(/sot-suggestion/i)).toBeNull();
  expect(screen.queryByRole("button", { name: "Chốt làm SoT" })).toBeNull();
  expect(screen.queryByText("Gợi ý chốt Source of Truth")).toBeNull();
});

test("SotPanel renders clean AI-distilled SoT cards without manual creation controls and supports Thu hồi", async () => {
  const decision = makeDecision({
    id: "22222222-2222-4222-8222-222222222222",
    title: "Cơ sở dữ liệu chính: MySQL",
  });

  let revokedId: string | null = null;
  vi.stubGlobal(
    "fetch",
    vi.fn<typeof globalThis.fetch>().mockImplementation(async (input, init) => {
      const { pathname } = new URL(String(input));
      if (pathname.endsWith("/sot-decisions") && (!init?.method || init.method === "GET")) {
        return Response.json({ items: revokedId ? [] : [decision] });
      }
      if (pathname.endsWith(`/sot-decisions/${decision.id}/revoke`) && init?.method === "POST") {
        revokedId = decision.id;
        return Response.json({ ...decision, status: "REVOKED" });
      }
      return Response.json({ items: [] });
    }),
  );

  renderWithQuery(<SotPanel userId="user-1" projectId="project-1" />);

  await screen.findByText("Cơ sở dữ liệu chính: MySQL");
  expect(screen.getByText("AI hệ thống tự động cô đọng từ hội thoại")).toBeTruthy();
  expect(screen.getByText("Đang hiệu lực")).toBeTruthy();
  expect(screen.getByText("Backend / Database")).toBeTruthy();
  expect(screen.getByText("Turn #18")).toBeTruthy();

  expect(screen.queryByRole("button", { name: /Tạo SoT/i })).toBeNull();
  expect(screen.queryByRole("switch", { name: /Tự động chốt SoT/i })).toBeNull();
  expect(screen.queryByText(/Evidence: AVAILABLE/i)).toBeNull();
  expect(screen.queryByRole("button", { name: /Supersede/i })).toBeNull();

  fireEvent.click(screen.getByRole("button", { name: "Thu hồi" }));
  const dialog = await screen.findByRole("dialog");
  fireEvent.click(within(dialog).getByRole("button", { name: "Xác nhận Revoke" }));

  await waitFor(() => expect(revokedId).toBe(decision.id));
});
