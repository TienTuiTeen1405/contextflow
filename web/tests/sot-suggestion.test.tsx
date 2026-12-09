import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { afterEach, expect, test, vi } from "vitest";
import type { SotDecisionView } from "@/modules/knowledge/api/sot.api";
import { SotPanel } from "@/modules/knowledge/components/sot-panel";
import {
  findMatchingActiveSot,
  parseSotSuggestionFromReply,
} from "@/modules/knowledge/lib/sot-suggestion";
import type { Turn } from "@/modules/workspace/api/chat.api";
import { StageChatPanel } from "@/modules/workspace/components/stage-chat-panel";
import {
  AUTO_COMMIT_SOT_STORAGE_KEY,
  useWorkspaceUi,
} from "@/store/workspace-ui.store";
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

function makeSuggestionTurn(turnId: string): Turn {
  return {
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
    assistantText: [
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
    ].join("\n"),
    createdAt: timestamp,
  };
}

afterEach(() => {
  window.localStorage.removeItem(AUTO_COMMIT_SOT_STORAGE_KEY);
  useWorkspaceUi.setState({ autoCommitSot: false });
  useWorkspaceUi.getState().resetWorkspaceUi();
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

  const withTrailingSentence = [
    "Đã chốt sử dụng **MySQL**.",
    "",
    "```sot-suggestion   ",
    JSON.stringify({
      action: "CREATE",
      title: "Dùng MySQL",
      scopeDescription: "Database",
      decisionContent: "Sử dụng MySQL 8.",
      rationale: "Ổn định.",
    }),
    "```",
    "",
    "Bạn có muốn thiết kế schema ngay không?",
  ].join("\n");
  const parsedTrailing = parseSotSuggestionFromReply(withTrailingSentence);
  expect(parsedTrailing.suggestion?.title).toBe("Dùng MySQL");
  expect(parsedTrailing.cleanMarkdown).toBe(
    "Đã chốt sử dụng **MySQL**.\n\nBạn có muốn thiết kế schema ngay không?",
  );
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

test("1-click Chốt ngay commits SoT directly without modal and supports Hoàn tác", async () => {
  vi.stubGlobal(
    "matchMedia",
    vi.fn(() => ({ matches: true })),
  );
  Element.prototype.scrollIntoView = vi.fn();

  const turnId = "11111111-1111-4111-8111-111111111111";
  const createdDecisionId = "22222222-2222-4222-8222-222222222222";
  const turn = makeSuggestionTurn(turnId);

  let postedBody: Record<string, unknown> | null = null;
  let revokedDecisionId: string | null = null;

  vi.stubGlobal(
    "fetch",
    vi.fn<typeof globalThis.fetch>().mockImplementation(async (input, init) => {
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
      if (pathname.endsWith("/sot-decisions") && init?.method === "POST") {
        postedBody = JSON.parse(String(init.body)) as Record<string, unknown>;
        return Response.json(
          makeDecision({
            id: createdDecisionId,
            title: "Cơ sở dữ liệu MySQL",
          }),
          { status: 201 },
        );
      }
      if (
        pathname.endsWith(`/sot-decisions/${createdDecisionId}/revoke`) &&
        init?.method === "POST"
      ) {
        revokedDecisionId = createdDecisionId;
        return Response.json(
          makeDecision({
            id: createdDecisionId,
            title: "Cơ sở dữ liệu MySQL",
            status: "REVOKED",
          }),
        );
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

  await screen.findByText("Gợi ý chốt Source of Truth");
  expect(screen.queryByText(/sot-suggestion/i)).toBeNull();

  fireEvent.click(screen.getByRole("button", { name: "Chốt ngay" }));

  await waitFor(() => expect(postedBody).not.toBeNull());
  expect(screen.queryByRole("dialog")).toBeNull();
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

  const revokeBtn = await screen.findByRole("button", { name: "Hoàn tác" });
  fireEvent.click(revokeBtn);

  await waitFor(() => expect(revokedDecisionId).toBe(createdDecisionId));
  await screen.findByRole("button", { name: "Chốt ngay" });
}, 15000);

test("Sửa opens SotFormDialog pre-filled with suggestion and MAIN_TURN evidence", async () => {
  vi.stubGlobal(
    "matchMedia",
    vi.fn(() => ({ matches: true })),
  );
  Element.prototype.scrollIntoView = vi.fn();

  const turnId = "33333333-3333-4333-8333-333333333333";
  const turn = makeSuggestionTurn(turnId);
  let postedBody: Record<string, unknown> | null = null;

  vi.stubGlobal(
    "fetch",
    vi.fn<typeof globalThis.fetch>().mockImplementation(async (input, init) => {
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
      if (pathname.endsWith("/sot-decisions") && init?.method === "POST") {
        postedBody = JSON.parse(String(init.body)) as Record<string, unknown>;
        return Response.json(
          makeDecision({
            id: "44444444-4444-4444-8444-444444444444",
            title: "Cơ sở dữ liệu MySQL",
          }),
          { status: 201 },
        );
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

  await screen.findByText("Gợi ý chốt Source of Truth");
  fireEvent.click(screen.getByRole("button", { name: "Sửa" }));

  const dialog = await screen.findByRole("dialog");
  expect(within(dialog).getByDisplayValue("Cơ sở dữ liệu MySQL")).toBeTruthy();
  expect(within(dialog).getByText("Turn #1")).toBeTruthy();

  fireEvent.click(within(dialog).getByRole("checkbox"));
  fireEvent.click(within(dialog).getByRole("button", { name: "Xác nhận tạo SoT" }));

  await waitFor(() => expect(postedBody).not.toBeNull());
  expect(postedBody).toMatchObject({
    userConfirmed: true,
    title: "Cơ sở dữ liệu MySQL",
  });
}, 15000);

test("auto-commit SoT toggle persists to localStorage, syncs with SotPanel, and does not commit historical turns", async () => {
  vi.stubGlobal(
    "matchMedia",
    vi.fn(() => ({ matches: true })),
  );
  Element.prototype.scrollIntoView = vi.fn();
  window.localStorage.setItem(AUTO_COMMIT_SOT_STORAGE_KEY, "true");

  const turnId = "55555555-5555-4555-8555-555555555555";
  const turn = makeSuggestionTurn(turnId);
  let postCount = 0;

  vi.stubGlobal(
    "fetch",
    vi.fn<typeof globalThis.fetch>().mockImplementation(async (input, init) => {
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
      if (pathname.endsWith("/sot-decisions") && init?.method === "POST") {
        postCount += 1;
        return Response.json({ items: [] }, { status: 201 });
      }
      return Response.json({ items: [] });
    }),
  );

  renderWithQuery(
    <div>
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
      />
      <SotPanel userId="user-1" projectId="project-1" />
    </div>,
  );

  await screen.findByText("Gợi ý chốt Source of Truth");
  expect(postCount).toBe(0);

  const panelToggle = screen.getByRole("switch", { name: "Tự động chốt SoT" });
  expect(panelToggle.getAttribute("aria-checked")).toBe("true");

  fireEvent.click(panelToggle);
  expect(window.localStorage.getItem(AUTO_COMMIT_SOT_STORAGE_KEY)).toBe("false");
  expect(
    screen
      .getByRole("switch", { name: "Tự động chốt" })
      .getAttribute("aria-checked"),
  ).toBe("false");
}, 15000);

test("Chốt làm SoT on a plain turn auto-fills all 4 fields and MAIN_TURN evidence", async () => {
  vi.stubGlobal(
    "matchMedia",
    vi.fn(() => ({ matches: true })),
  );
  Element.prototype.scrollIntoView = vi.fn();

  const turnId = "66666666-6666-4666-8666-666666666666";
  const plainTurn: Turn = {
    id: turnId,
    projectId: "project-1",
    conversationId: "conv-1",
    mainStageId: "stage-1",
    subBranchId: null,
    chapterId: null,
    sequenceNo: 18,
    subBranchCount: 0,
    sourceRevision: 1,
    userContentBlocks: [
      { type: "TEXT", text: "Chốt sử dụng PostgreSQL 16 cho hệ thống" },
    ],
    quotes: [],
    mainReferences: [],
    assistantText:
      "**PostgreSQL 16** là lựa chọn chính thức cho toàn bộ dữ liệu quan hệ và vector search.",
    createdAt: timestamp,
  };

  let postedBody: Record<string, unknown> | null = null;
  vi.stubGlobal(
    "fetch",
    vi.fn<typeof globalThis.fetch>().mockImplementation(async (input, init) => {
      const { pathname } = new URL(String(input));
      if (pathname.endsWith("/credential")) return Response.json({ status: "NONE" });
      if (pathname.endsWith("/stages/stage-1/turns")) {
        return Response.json({ items: [plainTurn], hasMore: false });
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
            id: "77777777-7777-4777-8777-777777777777",
            title: String(postedBody.title ?? "SoT"),
          }),
          { status: 201 },
        );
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

  const lockBtn = await screen.findByRole("button", { name: "Chốt làm SoT" });
  fireEvent.click(lockBtn);

  const dialog = await screen.findByRole("dialog");
  expect(
    within(dialog).getByDisplayValue("Chốt sử dụng PostgreSQL 16 cho hệ thống"),
  ).toBeTruthy();
  expect(within(dialog).getByDisplayValue("Toàn dự án")).toBeTruthy();
  expect(
    within(dialog).getByDisplayValue(
      "PostgreSQL 16 là lựa chọn chính thức cho toàn bộ dữ liệu quan hệ và vector search.",
    ),
  ).toBeTruthy();
  expect(within(dialog).getByText("Turn #18")).toBeTruthy();

  fireEvent.click(within(dialog).getByRole("checkbox"));
  fireEvent.click(
    within(dialog).getByRole("button", { name: "Xác nhận tạo SoT" }),
  );

  await waitFor(() => expect(postedBody).not.toBeNull());
  expect(postedBody).toMatchObject({
    userConfirmed: true,
    title: "Chốt sử dụng PostgreSQL 16 cho hệ thống",
    scopeDescription: "Toàn dự án",
    decisionContent:
      "PostgreSQL 16 là lựa chọn chính thức cho toàn bộ dữ liệu quan hệ và vector search.",
    evidences: [
      {
        evidenceKind: "MAIN_TURN",
        evidenceSourceId: turnId,
        displayLabel: "Turn #18",
      },
    ],
  });
}, 15000);
