import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { expect, test, vi } from "vitest";
import { queryKeys } from "@/lib/api/query-keys";
import type {
  DeletionSession,
  DeletionStage,
} from "@/modules/project/api/deletion.api";
import { DeletionSessionDialog } from "@/modules/workspace/components/deletion-session-dialog";
import { renderWithQuery } from "./render-with-query";

const stage: DeletionStage = {
  stageId: "stage-one",
  stageTitle: "Stage One",
  stageOrder: 1,
  stageStatus: "REVIEW_REQUIRED",
  condensationJobId: "job",
  errorCode: null,
  skipWarningAcknowledged: false,
  draftUnits: [{ title: "Draft", content: "Draft content" }],
  savedKnowledgeItemIds: [],
};
const secondStage = {
  ...stage,
  stageId: "stage-two",
  stageTitle: "Stage Two",
  stageOrder: 2,
};
const session: DeletionSession = {
  sessionId: "session",
  targetType: "CONVERSATION",
  targetId: "conversation",
  projectId: "project",
  status: "PREPARING",
  canExecute: false,
  createdAt: "2026-12-09T00:00:00Z",
  updatedAt: "2026-12-09T00:00:00Z",
  finishedAt: null,
  stages: [stage, secondStage],
};

function openSession() {
  const onFinished = vi.fn();
  const onClose = vi.fn();
  const { client } = renderWithQuery(
    <DeletionSessionDialog
      userId="user"
      projectId="project"
      target={{ sessionId: "session", conversationId: "conversation" }}
      onStarted={vi.fn()}
      onClose={onClose}
      onFinished={onFinished}
    />,
  );
  return { client, onFinished, onClose, dialog: screen.getByRole("dialog") };
}

test.each(["Escape", "X", "Backdrop", "Footer"])(
  "forgets a terminal session dismissed via %s",
  async (method) => {
    vi.stubGlobal(
      "fetch",
      vi
        .fn()
        .mockResolvedValue(
          Response.json({ ...session, status: "CANCELLED", stages: [] }),
        ),
    );
    const { dialog, onClose, onFinished } = openSession();
    await within(dialog).findByText("Phiên xóa đã kết thúc.");

    if (method === "Escape") fireEvent.keyDown(window, { key: "Escape" });
    else if (method === "Backdrop") fireEvent.mouseDown(dialog.parentElement!);
    else
      fireEvent.click(
        within(dialog).getByRole("button", {
          name: method === "X" ? "Đóng hộp thoại" : "Đóng",
        }),
      );

    expect(onFinished).toHaveBeenCalledExactlyOnceWith("session");
    expect(onClose).not.toHaveBeenCalled();
  },
);

test("forgets a missing session when dismissed after a 404", async () => {
  vi.stubGlobal(
    "fetch",
    vi
      .fn()
      .mockResolvedValue(
        Response.json(
          { error: { code: "RESOURCE_NOT_FOUND" } },
          { status: 404 },
        ),
      ),
  );
  const { dialog, onClose, onFinished } = openSession();
  await within(dialog).findByText("Không thể xử lý phiên xóa");
  fireEvent.click(within(dialog).getByRole("button", { name: "Đóng" }));
  expect(onFinished).toHaveBeenCalledExactlyOnceWith("session");
  expect(onClose).not.toHaveBeenCalled();
});

test("refreshes workspace queries when polling discovers completion", async () => {
  const fetch = vi
    .fn<typeof globalThis.fetch>()
    .mockResolvedValueOnce(
      Response.json({ ...session, status: "EXECUTING", stages: [] }),
    )
    .mockResolvedValueOnce(
      Response.json({ ...session, status: "COMPLETED", stages: [] }),
    );
  vi.stubGlobal("fetch", fetch);
  const { client, dialog } = openSession();
  const projectKey = queryKeys.project("user", "project");
  client.setQueryData(projectKey, { id: "project" });
  client.setQueryData(queryKeys.project("user", "other-project"), {
    id: "other-project",
  });
  await within(dialog).findByText("Đã xóa dữ liệu.", {}, { timeout: 4000 });
  await waitFor(() =>
    expect(client.getQueryState(projectKey)?.isInvalidated).toBe(true),
  );
  expect(
    client.getQueryState(queryKeys.project("user", "other-project"))
      ?.isInvalidated,
  ).toBe(false);
  expect(
    client.getQueryState(
      queryKeys.deletionSession("user", "project", "session"),
    )?.isInvalidated,
  ).toBe(false);
  expect(fetch).toHaveBeenCalledTimes(2);
});

test("keeps other stage drafts mounted and disables controls during a pending write", async () => {
  let finish: ((response: Response) => void) | undefined;
  vi.stubGlobal(
    "fetch",
    vi
      .fn<typeof globalThis.fetch>()
      .mockImplementation(async (_url, request) => {
        if (request?.method === "POST")
          return new Promise((resolve) => {
            finish = resolve;
          });
        return Response.json(session);
      }),
  );
  const { dialog } = openSession();
  const [first, second] = await within(dialog).findAllByRole("button", {
    name: "Duyệt và lưu vào KB",
  });
  const secondInput = (await within(dialog).findAllByLabelText("Nội dung"))[1];
  fireEvent.change(secondInput, { target: { value: "Local edit" } });
  fireEvent.click(first);
  await waitFor(() => expect(second.matches(":disabled")).toBe(true));
  expect(within(dialog).getAllByLabelText("Nội dung")[1]).toBe(secondInput);
  expect((secondInput as HTMLTextAreaElement).value).toBe("Local edit");

  finish?.(
    Response.json({
      ...session,
      stages: [{ ...stage, stageStatus: "SAVED" }, secondStage],
    }),
  );
  await waitFor(() => expect(second.matches(":disabled")).toBe(false));
  expect(within(dialog).getByLabelText("Nội dung")).toBe(secondInput);
});
