import { fireEvent, screen, waitFor } from "@testing-library/react";
import { afterEach, expect, test, vi } from "vitest";
import type { components } from "@/lib/api/generated/public";
import type { Turn } from "@/modules/workspace/api/chat.api";
import { DualPaneViewer } from "@/modules/knowledge/components/dual-pane-viewer";
import { ProjectWorkspaceScreen } from "@/modules/workspace/components/project-workspace-screen";
import { useWorkspaceUi } from "@/store/workspace-ui.store";
import { renderWithQuery } from "./render-with-query";

type Schemas = components["schemas"];
const timestamp = "2026-12-09T00:00:00Z";

const project = {
  id: "project-1",
  name: "Project test",
  description: null,
  projectIntelligenceEnabled: true,
  status: "ACTIVE",
  createdAt: timestamp,
  updatedAt: timestamp,
} satisfies Schemas["ProjectView"];

const conversation = {
  id: "conv-1",
  projectId: project.id,
  title: "Hội thoại mẫu",
  status: "ACTIVE",
  mainStageId: "stage-1",
  createdAt: timestamp,
  updatedAt: timestamp,
} satisfies Schemas["ConversationView"];

const stage = {
  id: conversation.mainStageId,
  stageOrder: 1,
  title: "Main 1",
  status: "ACTIVE",
  createdAt: timestamp,
} satisfies Schemas["StageView"];

const profile = {
  id: "user-1",
  email: "mock@example.test",
  displayName: "Test User",
  role: "USER",
  status: "ACTIVE",
  themePreference: "SYSTEM",
  hasLocalPassword: false,
  personalIntelligenceEnabled: true,
} satisfies Schemas["UserProfile"];

const anchorTurn = {
  id: "turn-main-1",
  projectId: project.id,
  conversationId: conversation.id,
  mainStageId: stage.id,
  subBranchId: null,
  chapterId: null,
  sequenceNo: 1,
  subBranchCount: 1,
  sourceRevision: 1,
  userContentBlocks: [{ type: "TEXT", text: "Bắt đầu dự án" }],
  quotes: [],
  mainReferences: [],
  assistantText: "Sẵn sàng trao đổi.",
  createdAt: timestamp,
} satisfies Turn;

const subBranchTurn = {
  id: "turn-sub-1",
  projectId: project.id,
  conversationId: conversation.id,
  mainStageId: stage.id,
  subBranchId: "branch-1",
  chapterId: null,
  sequenceNo: 1,
  subBranchCount: 0,
  sourceRevision: 1,
  userContentBlocks: [{ type: "TEXT", text: "Mình chọn PostgreSQL" }],
  quotes: [],
  mainReferences: [],
  assistantText: "Đã ghi nhận PostgreSQL ở nhánh phụ.",
  createdAt: timestamp,
} satisfies Turn;

const canonicalSubBranchContent =
  "User: Mình chọn PostgreSQL\nAssistant: Đã ghi nhận PostgreSQL ở nhánh phụ.";

afterEach(() => {
  useWorkspaceUi.getState().resetWorkspaceUi();
  vi.unstubAllGlobals();
});

test("DualPaneViewer quotes full or selected sub-branch content to Main or current branch", async () => {
  const onAttachQuote = vi.fn();
  useWorkspaceUi.getState().openDualPane("SUB_BRANCH_TURN", subBranchTurn.id);

  vi.stubGlobal(
    "fetch",
    vi.fn<typeof globalThis.fetch>().mockImplementation(async (input) => {
      const { pathname } = new URL(String(input));
      if (pathname.endsWith(`/sources/SUB_BRANCH_TURN/${subBranchTurn.id}`)) {
        return Response.json({
          sourceKind: "SUB_BRANCH_TURN",
          sourceId: subBranchTurn.id,
          sourceRevision: 1,
          sourceLinkStatus: "AVAILABLE",
          title: "Turn #1 (Sub-Branch)",
          content: canonicalSubBranchContent,
          updatedAt: timestamp,
        });
      }
      return Response.json({ error: { code: "NOT_FOUND" } }, { status: 404 });
    }),
  );

  renderWithQuery(
    <DualPaneViewer
      userId={profile.id}
      projectId={project.id}
      isInSubBranch
      onAttachQuote={onAttachQuote}
    />,
  );

  const fullMainButton = await screen.findByRole("button", {
    name: "Trích toàn bộ vào Main",
  });
  fireEvent.click(fullMainButton);

  await waitFor(() => expect(onAttachQuote).toHaveBeenCalledTimes(1));
  const [fullQuote, fullTarget] = onAttachQuote.mock.calls[0];
  expect(fullTarget).toBe("main");
  expect(fullQuote.sourceKind).toBe("SUB_BRANCH_TURN");
  expect(fullQuote.locator.charStart).toBe(0);
  expect(fullQuote.locator.charEnd).toBe(canonicalSubBranchContent.length);
  expect(fullQuote.contentHashSha256Hex).toMatch(/^[0-9a-f]{64}$/);

  const textarea = screen.getByLabelText("Nội dung nguồn Dual-Pane") as HTMLTextAreaElement;
  textarea.selectionStart = 6;
  textarea.selectionEnd = 26;
  fireEvent.select(textarea);

  const partialMainButton = await screen.findByRole("button", {
    name: "Trích dẫn vào Main",
  });
  fireEvent.click(partialMainButton);

  await waitFor(() => expect(onAttachQuote).toHaveBeenCalledTimes(2));
  expect(onAttachQuote.mock.calls[1][1]).toBe("main");
  expect(onAttachQuote.mock.calls[1][0].snapshotText).toBe(
    canonicalSubBranchContent.slice(6, 26),
  );

  textarea.selectionStart = 6;
  textarea.selectionEnd = 26;
  fireEvent.select(textarea);

  const currentBranchButton = await screen.findByRole("button", {
    name: "Vào nhánh này",
  });
  fireEvent.click(currentBranchButton);

  await waitFor(() => expect(onAttachQuote).toHaveBeenCalledTimes(3));
  expect(onAttachQuote.mock.calls[2][1]).toBe("current");
});

test("sub-branch turn quotes attach to Main Stage and switch workspace back to Main", async () => {
  vi.stubGlobal(
    "matchMedia",
    vi.fn(() => ({ matches: true })),
  );
  Element.prototype.scrollIntoView = vi.fn();
  vi.stubGlobal(
    "fetch",
    vi.fn<typeof globalThis.fetch>().mockImplementation(async (input) => {
      const { pathname } = new URL(String(input));
      if (pathname === "/api/v1/me") return Response.json(profile);
      if (pathname.endsWith("/credential"))
        return Response.json({ status: "NONE" });
      if (pathname.endsWith(`/projects/${project.id}`))
        return Response.json(project);
      if (pathname.endsWith("/conversations"))
        return Response.json({ items: [conversation] });
      if (pathname.endsWith("/outline")) {
        return Response.json({
          stages: [stage],
          chapters: [],
          subBranches: [
            {
              id: "branch-1",
              mainStageId: stage.id,
              anchorTurnId: anchorTurn.id,
              title: "Nhánh DB",
            },
          ],
        });
      }
      if (pathname.endsWith(`/stages/${stage.id}/turns`)) {
        return Response.json({ items: [anchorTurn], hasMore: false });
      }
      if (pathname.endsWith("/sub-branches/branch-1/turns")) {
        return Response.json({
          anchor: anchorTurn,
          items: [subBranchTurn],
          nextAfterSequence: 1,
          hasMore: false,
        });
      }
      if (pathname.endsWith("/context-indicator")) {
        return Response.json({
          scope: "MAIN_STAGE",
          stageId: stage.id,
          subBranchId: null,
          estimatedInputTokens: 100,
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
      if (pathname.endsWith("/deletion-sessions")) return Response.json({ items: [] });
      if (pathname.endsWith("/knowledge-items")) return Response.json({ items: [] });
      if (pathname.endsWith("/sot-decisions")) return Response.json({ items: [] });
      if (pathname.endsWith(`/sources/SUB_BRANCH_TURN/${subBranchTurn.id}`)) {
        return Response.json({
          sourceKind: "SUB_BRANCH_TURN",
          sourceId: subBranchTurn.id,
          sourceRevision: 1,
          sourceLinkStatus: "AVAILABLE",
          title: "Turn #1 (Sub-Branch)",
          content: canonicalSubBranchContent,
          updatedAt: timestamp,
        });
      }
      return Response.json({ items: [] });
    }),
  );

  renderWithQuery(<ProjectWorkspaceScreen projectId={project.id} />);

  fireEvent.click(
    await screen.findByRole("button", { name: /Nhánh DB/i }, { timeout: 5000 }),
  );

  const quoteAction = await screen.findByRole(
    "button",
    { name: "Trích dẫn vào Main" },
    { timeout: 4000 },
  );
  fireEvent.click(quoteAction);

  const [attachFull] = await screen.findAllByRole(
    "button",
    { name: "Trích toàn bộ vào Main" },
    { timeout: 4000 },
  );
  fireEvent.click(attachFull);

  await screen.findByLabelText(
    "Nội dung tin nhắn cho Main Stage",
    {},
    { timeout: 4000 },
  );
  expect(
    screen.getAllByText(
      `SUB_BRANCH_TURN [0..${canonicalSubBranchContent.length}]`,
    ).length,
  ).toBeGreaterThanOrEqual(1);
  expect(screen.getByRole("button", { name: "Gỡ trích dẫn" })).toBeTruthy();
}, 15000);
