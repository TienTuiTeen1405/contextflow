import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { afterEach, expect, test, vi } from "vitest";
import type { SotDecisionView } from "@/modules/knowledge/api/sot.api";
import {
  findMatchingActiveSot,
  parseSotSuggestionFromReply,
} from "@/modules/knowledge/lib/sot-suggestion";
import type { Turn } from "@/modules/workspace/api/chat.api";
import { StageChatPanel } from "@/modules/workspace/components/stage-chat-panel";
import { renderWithQuery } from "./render-with-query";

const timestamp = "2026-12-09T10:00:00Z";

function makeDecision(
  overrides: Partial<SotDecisionView> & { id: string; title: string },
): SotDecisionView {
  return {
    projectId: "project-1",
    status: "ACTIVE",
    scopeDescription: "Database",
    decisionContent: "Use MySQL 8",
    rationale: "Existing team expertise",
    supersedesDecisionId: null,
    confirmedByUserId: "user-1",
    confirmedAt: timestamp,
    createdAt: timestamp,
    updatedAt: timestamp,
    sourceRevision: 1,
    evidenceStatus: "AVAILABLE",
    evidences: [],
    ...overrides,
  };
}

afterEach(() => {
  vi.unstubAllGlobals();
});

test("parseSotSuggestionFromReply parses CREATE and SUPERSEDE blocks and strips raw fence", () => {
  const reply = [
    "Chúng ta sẽ dùng **MySQL 8** cho dự án này.",
    "",
    "```sot-suggestion",
    JSON.stringify({
      action: "SUPERSEDE",
      title: "Chọn MySQL 8 làm cơ sở dữ liệu chính",
      scopeDescription: "Database Layer",
      decisionContent: "Sử dụng MySQL 8 thay cho PostgreSQL.",
      rationale: "Phù hợp hạ tầng hosting hiện tại.",
      targetTitle: "Chọn PostgreSQL",
    }),
    "```",
  ].join("\n");

  const parsed = parseSotSuggestionFromReply(reply);
  expect(parsed.hasIncompleteSuggestionBlock).toBe(false);
  expect(parsed.cleanMarkdown).toBe("Chúng ta sẽ dùng **MySQL 8** cho dự án này.");
  expect(parsed.suggestion).toEqual({
    action: "SUPERSEDE",
    title: "Chọn MySQL 8 làm cơ sở dữ liệu chính",
    scopeDescription: "Database Layer",
    decisionContent: "Sử dụng MySQL 8 thay cho PostgreSQL.",
    rationale: "Phù hợp hạ tầng hosting hiện tại.",
    targetTitle: "Chọn PostgreSQL",
  });
});

test("parseSotSuggestionFromReply hides incomplete streaming fence and handles invalid JSON safely", () => {
  const streaming =
    "Đang chốt quyết định.\n\n```sot-suggestion\n{\"action\":\"CREATE\",\"title\":\"Đang";
  const parsedStreaming = parseSotSuggestionFromReply(streaming);
  expect(parsedStreaming.cleanMarkdown).toBe("Đang chốt quyết định.");
  expect(parsedStreaming.suggestion).toBeNull();
  expect(parsedStreaming.hasIncompleteSuggestionBlock).toBe(true);

  const malformed =
    "Nội dung bình thường.\n\n```sot-suggestion\n{not-valid-json}\n```";
  const parsedMalformed = parseSotSuggestionFromReply(malformed);
  expect(parsedMalformed.cleanMarkdown).toBe(malformed);
  expect(parsedMalformed.suggestion).toBeNull();
  expect(parsedMalformed.hasIncompleteSuggestionBlock).toBe(false);
});

test("findMatchingActiveSot matches ACTIVE decision by targetTitle and avoids ambiguous matches", () => {
  const active = makeDecision({ id: "sot-1", title: "Database chính" });
  const revoked = makeDecision({
    id: "sot-2",
    title: "Database cũ",
    status: "REVOKED",
  });
  const superseded = makeDecision({
    id: "sot-3",
    title: "Database cũ 2",
    status: "SUPERSEDED",
  });

  const matched = findMatchingActiveSot([revoked, superseded, active], {
    action: "SUPERSEDE",
    title: "Dùng MySQL",
    scopeDescription: "Database",
    decisionContent: "MySQL",
    rationale: "Fast",
    targetTitle: "database chính",
  });
  expect(matched?.id).toBe("sot-1");

  const ambiguous = findMatchingActiveSot(
    [
      makeDecision({ id: "a", title: "DB Core" }),
      makeDecision({ id: "b", title: "DB Analytics" }),
    ],
    {
      action: "SUPERSEDE",
      title: "Dùng MySQL",
      scopeDescription: "Database",
      decisionContent: "MySQL",
      rationale: "Fast",
      targetTitle: "DB",
    },
  );
  expect(ambiguous).toBeNull();
});

test("StageChatPanel renders SoT suggestion card and submits confirmed SoT with MAIN_TURN evidence", async () => {
  vi.stubGlobal(
    "matchMedia",
    vi.fn(() => ({ matches: true })),
  );
  Element.prototype.scrollIntoView = vi.fn();

  const turnId = "11111111-1111-4111-8111-111111111111";
  const suggestionReply = [
    "Đã ghi nhận lựa chọn **MySQL**.",
    "",
    "```sot-suggestion",
    JSON.stringify({
      action: "CREATE",
      title: "Cơ sở dữ liệu MySQL",
      scopeDescription: "Toàn dự án",
      decisionContent: "Sử dụng MySQL làm cơ sở dữ liệu chính.",
      rationale: "Phù hợp đội ngũ và hosting.",
    }),
    "```",
  ].join("\n");

  const turn: Turn = {
    id: turnId,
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
    assistantText: suggestionReply,
    createdAt: timestamp,
  };

  let postedBody: Record<string, unknown> | null = null;
  const fetchMock = vi
    .fn<typeof globalThis.fetch>()
    .mockImplementation(async (input, init) => {
      const { pathname } = new URL(String(input));
      if (pathname.endsWith("/credential")) {
        return Response.json({ status: "NONE" });
      }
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
      if (pathname.endsWith("/sot-decisions") && init?.method === "POST") {
        postedBody = JSON.parse(String(init.body)) as Record<string, unknown>;
        return Response.json(
          makeDecision({
            id: "22222222-2222-4222-8222-222222222222",
            title: "Cơ sở dữ liệu MySQL",
          }),
          { status: 201 },
        );
      }
      if (pathname.endsWith("/sot-decisions")) {
        return Response.json({ items: [] });
      }
      if (pathname.endsWith("/knowledge-items")) {
        return Response.json({ items: [] });
      }
      return Response.json({ items: [] });
    });

  vi.stubGlobal("fetch", fetchMock);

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

  await screen.findByText("Gợi ý chốt Source of Truth");
  expect(screen.queryByText(/sot-suggestion/i)).toBeNull();
  expect(screen.getByText("Cơ sở dữ liệu MySQL")).toBeTruthy();

  fireEvent.click(screen.getByRole("button", { name: "Xác nhận chốt SoT" }));

  const dialog = await screen.findByRole("dialog");
  const titleInput = within(dialog).getByDisplayValue(
    "Cơ sở dữ liệu MySQL",
  ) as HTMLInputElement;
  expect(titleInput).toBeTruthy();
  expect(within(dialog).getByText("Turn #1")).toBeTruthy();

  const confirmCheckbox = screen.getByRole("checkbox");
  fireEvent.click(confirmCheckbox);

  fireEvent.click(screen.getByRole("button", { name: "Xác nhận tạo SoT" }));

  await waitFor(() => expect(postedBody).not.toBeNull());
  expect(postedBody).toMatchObject({
    userConfirmed: true,
    title: "Cơ sở dữ liệu MySQL",
    scopeDescription: "Toàn dự án",
    decisionContent: "Sử dụng MySQL làm cơ sở dữ liệu chính.",
    rationale: "Phù hợp đội ngũ và hosting.",
    evidences: [
      {
        evidenceKind: "MAIN_TURN",
        evidenceSourceId: turnId,
        displayLabel: "Turn #1",
      },
    ],
  });
}, 15000);
