import { fireEvent, screen, within } from "@testing-library/react";
import { expect, test, vi } from "vitest";
import { ExportButton } from "@/modules/export";
import type { ExportJob, ExportTarget } from "@/modules/export/api/export.api";
import { renderWithQuery } from "./render-with-query";

const targets: ExportTarget[] = [
  { exportScope: "PERSONAL_INTELLIGENCE" },
  { exportScope: "PROJECT_ARCHIVE", projectId: "project" },
  { exportScope: "PROJECT_CONFIGURATION", projectId: "project" },
  {
    exportScope: "CONVERSATION",
    projectId: "project",
    conversationId: "conversation",
  },
];

function job(target: ExportTarget, status: ExportJob["status"] = "COMPLETED") {
  return Response.json({
    ...target,
    id: "export-id",
    status,
    fileName: "export.json",
    exportFormat: "JSON",
  });
}

function openExport() {
  fireEvent.click(screen.getByRole("button", { name: "Xuất dữ liệu" }));
  return within(screen.getByRole("dialog", { name: "Xuất dữ liệu" }));
}

test.each(targets)(
  "sends the correct payload for $exportScope and clears completed jobs on close",
  async (target) => {
    const fetch = vi
      .fn<typeof globalThis.fetch>()
      .mockResolvedValue(job(target));
    vi.stubGlobal("fetch", fetch);
    renderWithQuery(<ExportButton userId="user" targets={[target]} />);

    const dialog = openExport();
    fireEvent.change(dialog.getByLabelText("Định dạng"), {
      target: { value: "JSON" },
    });
    fireEvent.click(dialog.getByRole("button", { name: "Tạo tệp" }));
    await dialog.findByRole("button", { name: "Tải tệp" });

    const [url, request] = fetch.mock.calls[0];
    expect(new URL(String(url)).pathname).toBe("/api/v1/exports");
    expect(request?.method).toBe("POST");
    expect(new Headers(request?.headers).get("Idempotency-Key")).toBeTruthy();
    expect(JSON.parse(String(request?.body))).toEqual({
      ...target,
      exportFormat: "JSON",
    });

    fireEvent.keyDown(window, { key: "Escape" });
    expect(openExport().getByRole("button", { name: "Tạo tệp" })).toBeTruthy();
    expect(screen.queryByText("export.json")).toBeNull();
  },
);

test("clears a create error on close and reuses the key for the identical retry", async () => {
  const fetch = vi
    .fn<typeof globalThis.fetch>()
    .mockResolvedValueOnce(
      Response.json({ error: { code: "INTERNAL_ERROR" } }, { status: 500 }),
    )
    .mockResolvedValueOnce(job(targets[0]));
  vi.stubGlobal("fetch", fetch);
  renderWithQuery(<ExportButton userId="user" targets={[targets[0]]} />);

  const dialog = openExport();
  fireEvent.click(dialog.getByRole("button", { name: "Tạo tệp" }));
  await dialog.findByText("Không thể xuất dữ liệu");
  fireEvent.click(dialog.getByRole("button", { name: "Đóng" }));
  const reopened = openExport();
  expect(reopened.queryByText("Không thể xuất dữ liệu")).toBeNull();
  fireEvent.click(reopened.getByRole("button", { name: "Tạo tệp" }));
  await reopened.findByRole("button", { name: "Tải tệp" });
  const keys = fetch.mock.calls.map(([, request]) =>
    new Headers(request?.headers).get("Idempotency-Key"),
  );
  expect(keys).toEqual([keys[0], keys[0]]);
  expect(keys[0]).toBeTruthy();
});

test("keeps an in-progress export available when the modal is reopened", async () => {
  const fetch = vi
    .fn<typeof globalThis.fetch>()
    .mockResolvedValue(job(targets[0], "PROCESSING"));
  vi.stubGlobal("fetch", fetch);
  renderWithQuery(<ExportButton userId="user" targets={[targets[0]]} />);
  const dialog = openExport();
  fireEvent.click(dialog.getByRole("button", { name: "Tạo tệp" }));
  await dialog.findByText("Đang tạo tệp");
  fireEvent.click(dialog.getByRole("button", { name: "Đóng" }));
  expect(openExport().getByText("Đang tạo tệp")).toBeTruthy();
  expect(
    fetch.mock.calls.filter(([, request]) => request?.method === "POST"),
  ).toHaveLength(1);
});

test("downloads a Blob using the filename in the job when CORS hides the header", async () => {
  const fetch = vi
    .fn<typeof globalThis.fetch>()
    .mockResolvedValueOnce(job(targets[0]))
    .mockResolvedValueOnce(
      new Response("{}", { headers: { "Content-Type": "application/json" } }),
    );
  vi.stubGlobal("fetch", fetch);
  const createObjectURL = vi.fn(() => "blob:export");
  const revokeObjectURL = vi.fn();
  vi.stubGlobal(
    "URL",
    class extends URL {
      static createObjectURL = createObjectURL;
      static revokeObjectURL = revokeObjectURL;
    },
  );
  const clickedFiles: string[] = [];
  vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(function (
    this: HTMLAnchorElement,
  ) {
    clickedFiles.push(this.download);
  });
  renderWithQuery(<ExportButton userId="user" targets={[targets[0]]} />);
  const dialog = openExport();
  fireEvent.click(dialog.getByRole("button", { name: "Tạo tệp" }));
  fireEvent.click(await dialog.findByRole("button", { name: "Tải tệp" }));
  await vi.waitFor(() => expect(clickedFiles).toEqual(["export.json"]));
  const [url] = fetch.mock.calls[1];
  expect(new URL(String(url)).pathname).toBe(
    "/api/v1/exports/export-id/download",
  );
  expect(createObjectURL).toHaveBeenCalledWith(
    expect.objectContaining({ size: 2 }),
  );
  await vi.waitFor(
    () => expect(revokeObjectURL).toHaveBeenCalledWith("blob:export"),
    { timeout: 2000 },
  );
});
