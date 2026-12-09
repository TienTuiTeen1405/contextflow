import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { afterEach, expect, test, vi } from "vitest";
import type {
  KnowledgeItemDetailView,
  KnowledgeItemView,
} from "@/modules/knowledge/api/knowledge.api";
import { KnowledgeBasePanel } from "@/modules/knowledge/components/knowledge-base-panel";
import { useWorkspaceUi } from "@/store/workspace-ui.store";
import { renderWithQuery } from "./render-with-query";

const timestamp = "2026-12-09T10:00:00Z";

function makeKbItem(
  overrides: Partial<KnowledgeItemView> & { id: string },
): KnowledgeItemView {
  return {
    projectId: "project-1",
    itemType: "MAIN_TURN",
    sourceRevision: 2,
    title: "Cơ sở dữ liệu chính: MySQL",
    content: "Dự án sử dụng **MySQL** làm hệ quản trị cơ sở dữ liệu chính.",
    sourceLinkStatus: "AVAILABLE",
    sourceTombstoneLabel: null,
    createdAt: timestamp,
    updatedAt: timestamp,
    ...overrides,
  };
}

function makeKbDetail(
  item: KnowledgeItemView,
  embeddingStatus: KnowledgeItemDetailView["embeddingSummary"]["embeddingStatus"] = "INDEXED",
): KnowledgeItemDetailView {
  return {
    ...item,
    embeddingSummary: {
      embeddingStatus,
      totalChunks: 1,
      embeddedChunks: embeddingStatus === "INDEXED" ? 1 : 0,
      pendingChunks: embeddingStatus === "PENDING" ? 1 : 0,
      failedOrBlockedChunks: embeddingStatus === "FAILED" ? 1 : 0,
      lastErrorCode: embeddingStatus === "FAILED" ? "EMBED_DOWN" : null,
    },
  };
}

afterEach(() => {
  useWorkspaceUi.getState().resetWorkspaceUi();
  vi.unstubAllGlobals();
});

test("KnowledgeBasePanel renders clean Vietnamese labels, Markdown detail, and hides technical telemetry", async () => {
  const mainItem = makeKbItem({
    id: "kb-1",
    itemType: "MAIN_TURN",
    title: "Cơ sở dữ liệu chính: MySQL",
    content: "User: Chốt dùng MySQL\n\nAssistant: Dự án dùng **MySQL 8** cho lưu trữ.",
  });
  const noteItem = makeKbItem({
    id: "kb-2",
    itemType: "CONDENSED_CONTEXT_NOTE",
    title: "Ghi chú xác thực JWT",
    content: "Sử dụng JWT access token 15 phút.",
  });

  vi.stubGlobal(
    "fetch",
    vi.fn<typeof globalThis.fetch>().mockImplementation(async (input) => {
      const { pathname } = new URL(String(input));
      if (pathname.endsWith("/knowledge-items/kb-1")) {
        return Response.json(makeKbDetail(mainItem, "INDEXED"));
      }
      if (pathname.endsWith("/knowledge-items/kb-2")) {
        return Response.json(makeKbDetail(noteItem, "FAILED"));
      }
      if (pathname.endsWith("/knowledge-items")) {
        return Response.json({ items: [mainItem, noteItem] });
      }
      return Response.json({ items: [] });
    }),
  );

  renderWithQuery(<KnowledgeBasePanel userId="user-1" projectId="project-1" />);

  await screen.findByText("Cơ sở dữ liệu chính: MySQL");
  expect(
    screen.getByText("AI hệ thống tự động cô đọng tri thức dự án"),
  ).toBeTruthy();
  expect(screen.getAllByText("Hội thoại chính").length).toBeGreaterThanOrEqual(1);
  expect(screen.getAllByText("Ghi chú cô đọng").length).toBeGreaterThanOrEqual(1);

  expect(screen.queryByText("AVAILABLE")).toBeNull();
  expect(screen.queryByText("rev.2")).toBeNull();
  expect(screen.queryByText(/User:/)).toBeNull();

  const expandButtons = screen.getAllByRole("button", { name: "Xem thêm" });
  fireEvent.click(expandButtons[0]);

  await screen.findByText("MySQL 8");
  expect(screen.queryByText("Embedding Indexing")).toBeNull();
  expect(screen.queryByText(/Chunks:/)).toBeNull();

  const expandSecond = screen.getByRole("button", { name: "Xem thêm" });
  fireEvent.click(expandSecond);

  await screen.findByText("Lỗi lập chỉ mục tìm kiếm");
});

test("KnowledgeBasePanel deletes an item after confirmation", async () => {
  const item = makeKbItem({ id: "kb-del", title: "Mục cần xóa" });
  let deleted = false;

  vi.stubGlobal(
    "fetch",
    vi.fn<typeof globalThis.fetch>().mockImplementation(async (input, init) => {
      const { pathname } = new URL(String(input));
      if (pathname.endsWith(`/knowledge-items/${item.id}`) && init?.method === "DELETE") {
        deleted = true;
        return new Response(null, { status: 204 });
      }
      if (pathname.endsWith("/knowledge-items")) {
        return Response.json({ items: deleted ? [] : [item] });
      }
      return Response.json({ items: [] });
    }),
  );

  renderWithQuery(<KnowledgeBasePanel userId="user-1" projectId="project-1" />);
  await screen.findByText("Mục cần xóa");

  fireEvent.click(screen.getByRole("button", { name: "Xóa Mục cần xóa" }));
  const dialog = await screen.findByRole("dialog");
  fireEvent.click(within(dialog).getByRole("button", { name: "Xác nhận xóa" }));

  await waitFor(() => expect(deleted).toBe(true));
});
