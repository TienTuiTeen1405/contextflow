import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { expect, test, vi } from "vitest";
import type { components } from "@/lib/api/generated/public";
import { BranchActionDialog } from "@/modules/workspace/components/branch-action-dialog";
import { ChaptersDialog } from "@/modules/workspace/components/chapters-dialog";
import { ProjectWorkspaceScreen } from "@/modules/workspace/components/project-workspace-screen";
import { useWorkspaceUi } from "@/store/workspace-ui.store";
import { renderWithQuery } from "./render-with-query";

type Schemas = components["schemas"];
const timestamp = "2026-12-09T00:00:00Z";
const project = {
  id: "project",
  name: "Project test",
  description: null,
  projectIntelligenceEnabled: true,
  status: "ACTIVE",
  createdAt: timestamp,
  updatedAt: timestamp,
} satisfies Schemas["ProjectView"];
const conversation = {
  id: "conversation",
  projectId: project.id,
  title: "Hội thoại mẫu",
  status: "ACTIVE",
  mainStageId: "stage",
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
  id: "user",
  email: "mock@example.test",
  displayName: "Test User",
  role: "USER",
  status: "ACTIVE",
  themePreference: "SYSTEM",
  hasLocalPassword: false,
  personalIntelligenceEnabled: true,
} satisfies Schemas["UserProfile"];
const turn = {
  id: "anchor",
  projectId: project.id,
  conversationId: conversation.id,
  mainStageId: stage.id,
  subBranchId: null,
  chapterId: null,
  sequenceNo: 1,
  subBranchCount: 1,
  sourceRevision: 1,
  userContentBlocks: [{ type: "TEXT", text: "Tin nhắn neo" }],
  quotes: [],
  mainReferences: [],
  assistantText: "Phản hồi mẫu",
  createdAt: timestamp,
} satisfies Schemas["Turn"];

const branch = {
  id: "branch",
  mainStageId: stage.id,
  anchorTurnId: turn.id,
  title: "Nhánh thử",
};

function openWorkspace({
  projectStatus = "ACTIVE",
  conversationStatus = "ACTIVE",
  stageStatus = "ACTIVE",
  stageTurns = [],
  onCreateBranchRequest,
}: {
  projectStatus?: string;
  conversationStatus?: string;
  stageStatus?: string;
  stageTurns?: Schemas["Turn"][];
  onCreateBranchRequest?: (body: unknown) => void;
} = {}) {
  let createdBranches: (typeof branch)[] = [];
  Element.prototype.scrollIntoView = vi.fn();
  vi.stubGlobal(
    "matchMedia",
    vi.fn(() => ({ matches: true })),
  );
  vi.stubGlobal(
    "fetch",
    vi.fn<typeof globalThis.fetch>().mockImplementation(async (input, init) => {
      const { pathname } = new URL(String(input));
      if (pathname === "/api/v1/me") return Response.json(profile);
      if (pathname.endsWith("/credential"))
        return Response.json({ status: "NONE" });
      if (pathname.endsWith(`/projects/${project.id}`))
        return Response.json({ ...project, status: projectStatus });
      if (pathname.endsWith("/conversations"))
        return Response.json({
          items: [{ ...conversation, status: conversationStatus }],
        });
      if (pathname.endsWith("/outline")) {
        return Response.json({
          stages: [{ ...stage, status: stageStatus }],
          chapters: [],
          subBranches: [branch, ...createdBranches],
        });
      }
      if (
        init?.method === "POST" &&
        pathname.endsWith(`/stages/${stage.id}/sub-branches`)
      ) {
        const body = JSON.parse(String(init.body ?? "{}")) as {
          anchorTurnId: string;
          title: string;
        };
        onCreateBranchRequest?.(body);
        const created = {
          id: "created-branch",
          mainStageId: stage.id,
          anchorTurnId: body.anchorTurnId,
          title: body.title,
        };
        createdBranches = [created];
        return Response.json(created, { status: 201 });
      }
      if (pathname.includes("/sub-branches/") && pathname.endsWith("/turns")) {
        return Response.json({
          anchor: turn,
          items: [],
          nextAfterSequence: 0,
          hasMore: false,
        });
      }
      if (pathname.endsWith("/turns"))
        return Response.json({ items: stageTurns });
      if (pathname.endsWith("/context-box"))
        return Response.json({ items: [] });
      return Response.json({}, { status: 404 });
    }),
  );
  return renderWithQuery(<ProjectWorkspaceScreen projectId={project.id} />);
}

test.each([
  { stageStatus: "LOCKED_READONLY", writable: false },
  { stageStatus: "ACTIVE", writable: true },
])(
  "shows chapter management only on writable stages ($stageStatus)",
  async ({ stageStatus, writable }) => {
    openWorkspace({ stageStatus });
    const outline = within(
      await screen.findByRole("region", { name: "Conversation Outline" }),
    );
    await outline.findByText(stageStatus, { exact: true });
    expect(
      Boolean(outline.queryByRole("button", { name: "Quản lý chương" })),
    ).toBe(writable);
  },
);

test.each([{ projectStatus: "ARCHIVED" }, { conversationStatus: "ARCHIVED" }])(
  "explains the actual status blocking chat when %o",
  async (options) => {
    openWorkspace(options);
    await screen.findByText(/Trạng thái: ARCHIVED/);
    expect(screen.queryByText(/Trạng thái: ACTIVE/)).toBeNull();
  },
);

test("disables condensation until the branch contains its own turns", async () => {
  openWorkspace();
  fireEvent.click(await screen.findByRole("button", { name: branch.title }));
  await screen.findByText(/Lượt neo từ Main/);
  expect(
    (
      screen.getByRole("button", {
        name: "Cô đọng vào KB",
      }) as HTMLButtonElement
    ).disabled,
  ).toBe(true);
});

test("Escape closes the export modal before the workspace drawer", async () => {
  openWorkspace();
  fireEvent.click(
    await screen.findByRole("button", { name: "Source of Truth (SoT)" }),
  );
  expect(useWorkspaceUi.getState().rightPanelOpen).toBe(true);
  fireEvent.click(screen.getByRole("button", { name: "Xuất dữ liệu" }));
  expect(screen.getByRole("dialog", { name: "Xuất dữ liệu" })).toBeTruthy();

  fireEvent.keyDown(window, { key: "Escape" });
  expect(screen.queryByRole("dialog", { name: "Xuất dữ liệu" })).toBeNull();
  expect(useWorkspaceUi.getState().rightPanelOpen).toBe(true);
  fireEvent.keyDown(window, { key: "Escape" });
  expect(useWorkspaceUi.getState().rightPanelOpen).toBe(false);
});

test("restores an archived branch with a status-only PATCH", async () => {
  const fetch = vi
    .fn<typeof globalThis.fetch>()
    .mockResolvedValue(Response.json({ ...branch, status: "ACTIVE" }));
  vi.stubGlobal("fetch", fetch);
  const onClose = vi.fn();
  renderWithQuery(
    <BranchActionDialog
      action={{ kind: "edit" }}
      userId="user"
      projectId={project.id}
      conversationId={conversation.id}
      stageId={stage.id}
      branch={{ ...branch, status: "ARCHIVED" }}
      turns={[]}
      onClose={onClose}
      onSelectBranch={vi.fn()}
      onSelectStage={vi.fn()}
    />,
  );
  const dialog = within(screen.getByRole("dialog"));
  expect((dialog.getByRole("textbox") as HTMLInputElement).disabled).toBe(true);
  expect(
    (
      dialog.getByRole("button", {
        name: "Chỉnh sửa nhánh phụ",
      }) as HTMLButtonElement
    ).disabled,
  ).toBe(true);
  fireEvent.change(dialog.getByLabelText("Trạng thái"), {
    target: { value: "ACTIVE" },
  });
  fireEvent.click(dialog.getByRole("button", { name: "Chỉnh sửa nhánh phụ" }));
  await waitFor(() => expect(onClose).toHaveBeenCalledOnce());
  expect(fetch.mock.calls[0][1]?.method).toBe("PATCH");
  expect(JSON.parse(String(fetch.mock.calls[0][1]?.body))).toEqual({
    status: "ACTIVE",
  });
});

test("allows chapter AI jobs after the first poll fails", async () => {
  const fetch = vi
    .fn<typeof globalThis.fetch>()
    .mockImplementation(async (input) => {
      const { pathname } = new URL(String(input));
      if (pathname.endsWith("/main-reference-candidates")) {
        return Response.json({
          stages: [
            {
              id: stage.id,
              chapters: [
                {
                  id: "chapter",
                  mainStageId: stage.id,
                  title: "Chương thử",
                  displayOrder: 1,
                  startSequenceNo: 1,
                  endSequenceNo: 2,
                  sourceRevision: "1",
                },
              ],
            },
          ],
        });
      }
      if (pathname.endsWith("/detect-topics"))
        return Response.json({ jobId: "topics" });
      if (pathname.endsWith("/summaries/generate"))
        return Response.json({ jobId: "summary" });
      return Response.json(
        { error: { code: "INTERNAL_ERROR" } },
        { status: 500 },
      );
    });
  vi.stubGlobal("fetch", fetch);
  renderWithQuery(
    <ChaptersDialog
      userId="user"
      projectId={project.id}
      conversationId={conversation.id}
      stageId={stage.id}
      onClose={vi.fn()}
    />,
  );
  const topics = await screen.findByRole("button", {
    name: "Đề xuất chương bằng AI",
  });
  fireEvent.click(topics);
  await screen.findByText("Không tải được trạng thái.");
  expect((topics as HTMLButtonElement).disabled).toBe(false);
  fireEvent.click(screen.getByRole("button", { name: "Tạo tóm tắt" }));
  await waitFor(() =>
    expect(
      fetch.mock.calls.some(
        ([url, request]) =>
          String(url).endsWith("/summaries/generate") &&
          request?.method === "POST",
      ),
    ).toBe(true),
  );
});

test("nests sub-branches directly under their parent main stage in outline", async () => {
  const stage2 = {
    id: "stage-2",
    stageOrder: 2,
    title: "Main 2",
    status: "ACTIVE",
    createdAt: timestamp,
  } satisfies Schemas["StageView"];
  const branchStage1 = {
    id: "branch-1",
    mainStageId: stage.id,
    anchorTurnId: turn.id,
    title: "Nhánh của Main 1",
  };
  const branchStage2 = {
    id: "branch-2",
    mainStageId: stage2.id,
    anchorTurnId: "turn-2",
    title: "Nhánh của Main 2",
  };

  vi.stubGlobal(
    "matchMedia",
    vi.fn(() => ({ matches: true })),
  );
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
        return Response.json({
          items: [{ ...conversation, mainStageId: stage2.id }],
        });
      if (pathname.endsWith("/outline")) {
        return Response.json({
          stages: [{ ...stage, status: "LOCKED_READONLY" }, stage2],
          chapters: [],
          subBranches: [branchStage1, branchStage2],
        });
      }
      if (pathname.includes("/sub-branches/") && pathname.endsWith("/turns")) {
        return Response.json({
          anchor: turn,
          items: [],
          nextAfterSequence: 0,
          hasMore: false,
        });
      }
      if (pathname.endsWith("/turns")) return Response.json({ items: [] });
      if (pathname.endsWith("/context-box"))
        return Response.json({ items: [] });
      return Response.json({}, { status: 404 });
    }),
  );

  renderWithQuery(<ProjectWorkspaceScreen projectId={project.id} />);

  const stage1Branches = within(
    await screen.findByRole("list", { name: "Nhánh phụ của Main 1" }),
  );
  expect(
    stage1Branches.getByRole("button", { name: "Nhánh của Main 1" }),
  ).toBeTruthy();
  expect(
    stage1Branches.queryByRole("button", { name: "Nhánh của Main 2" }),
  ).toBeNull();

  const stage2Branches = within(
    await screen.findByRole("list", { name: "Nhánh phụ của Main 2" }),
  );
  const stage2BranchBtn = stage2Branches.getByRole("button", {
    name: "Nhánh của Main 2",
  });
  expect(
    stage2Branches.queryByRole("button", { name: "Nhánh của Main 1" }),
  ).toBeNull();

  fireEvent.click(stage2BranchBtn);
  await waitFor(() =>
    expect(stage2BranchBtn.getAttribute("aria-pressed")).toBe("true"),
  );
});

test("creates a sub-branch from the Outline sidebar only on ACTIVE stages", async () => {
  const { unmount } = openWorkspace({ stageStatus: "LOCKED_READONLY" });
  const lockedOutline = within(
    await screen.findByRole("region", { name: "Conversation Outline" }),
  );
  await lockedOutline.findByText("LOCKED_READONLY", { exact: true });
  expect(
    lockedOutline.queryByRole("button", { name: "Tạo nhánh phụ cho Main 1" }),
  ).toBeNull();
  unmount();

  const olderTurn: Schemas["Turn"] = {
    ...turn,
    id: "turn-1",
    sequenceNo: 1,
    userContentBlocks: [{ type: "TEXT", text: "Câu hỏi đầu" }],
  };
  const latestTurn: Schemas["Turn"] = {
    ...turn,
    id: "turn-2",
    sequenceNo: 2,
    userContentBlocks: [{ type: "TEXT", text: "Câu hỏi mới nhất" }],
  };
  const onCreateBranchRequest = vi.fn();
  openWorkspace({
    stageStatus: "ACTIVE",
    stageTurns: [olderTurn, latestTurn],
    onCreateBranchRequest,
  });

  const outline = within(
    await screen.findByRole("region", { name: "Conversation Outline" }),
  );
  const addBranchBtn = await outline.findByRole("button", {
    name: "Tạo nhánh phụ cho Main 1",
  });
  fireEvent.click(addBranchBtn);

  const dialog = within(await screen.findByRole("dialog"));
  const anchorSelect = (await dialog.findByLabelText(
    "Neo từ lượt Main",
  )) as HTMLSelectElement;
  expect(anchorSelect.value).toBe(latestTurn.id);

  fireEvent.change(dialog.getByLabelText("Tên nhánh phụ"), {
    target: { value: "Nhánh từ Outline" },
  });
  fireEvent.click(dialog.getByRole("button", { name: "Tạo nhánh phụ" }));

  await waitFor(() =>
    expect(onCreateBranchRequest).toHaveBeenCalledWith({
      anchorTurnId: latestTurn.id,
      title: "Nhánh từ Outline",
    }),
  );
  const createdBranchBtn = await outline.findByRole("button", {
    name: "Nhánh từ Outline",
  });
  await waitFor(() =>
    expect(createdBranchBtn.getAttribute("aria-pressed")).toBe("true"),
  );
});

test("blocks Outline sub-branch creation when the Main Stage has no turns", async () => {
  openWorkspace({ stageStatus: "ACTIVE", stageTurns: [] });
  const outline = within(
    await screen.findByRole("region", { name: "Conversation Outline" }),
  );
  fireEvent.click(
    await outline.findByRole("button", { name: "Tạo nhánh phụ cho Main 1" }),
  );

  const dialog = within(await screen.findByRole("dialog"));
  await dialog.findByText("Chưa có lượt hội thoại để neo nhánh phụ");
  fireEvent.change(dialog.getByLabelText("Tên nhánh phụ"), {
    target: { value: "Nhánh rỗng" },
  });
  expect(
    (dialog.getByRole("button", { name: "Tạo nhánh phụ" }) as HTMLButtonElement)
      .disabled,
  ).toBe(true);
});

test("uses default sub-branch title when left blank for AI auto-naming", async () => {
  const latestTurn: Schemas["Turn"] = {
    ...turn,
    id: "turn-2",
    sequenceNo: 2,
    userContentBlocks: [{ type: "TEXT", text: "Câu hỏi mới nhất" }],
  };
  const onCreateBranchRequest = vi.fn();
  openWorkspace({
    stageStatus: "ACTIVE",
    stageTurns: [latestTurn],
    onCreateBranchRequest,
  });

  const outline = within(
    await screen.findByRole("region", { name: "Conversation Outline" }),
  );
  fireEvent.click(
    await outline.findByRole("button", { name: "Tạo nhánh phụ cho Main 1" }),
  );

  const dialog = within(await screen.findByRole("dialog"));
  await dialog.findByLabelText("Neo từ lượt Main");
  fireEvent.click(dialog.getByRole("button", { name: "Tạo nhánh phụ" }));

  await waitFor(() =>
    expect(onCreateBranchRequest).toHaveBeenCalledWith({
      anchorTurnId: latestTurn.id,
      title: "Nhánh phụ mới",
    }),
  );
});
