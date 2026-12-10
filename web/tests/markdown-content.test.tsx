import { render, screen } from "@testing-library/react";
import { expect, test } from "vitest";
import { MarkdownContent } from "@/components/ui/markdown-content";

test("renders headings, bold, lists, code blocks, and GFM tables semantically", () => {
  const md = [
    "## Kiến trúc DB",
    "",
    "Dự án chọn **MySQL** với `utf8mb4`.",
    "",
    "1. Bước một",
    "2. Bước hai",
    "",
    "- Mục A",
    "- Mục B",
    "",
    "```sql",
    "SELECT 1;",
    "```",
    "",
    "| Thành phần | Trạng thái |",
    "| --- | --- |",
    "| Core | OK |",
  ].join("\n");

  const { container } = render(<MarkdownContent content={md} />);

  expect(screen.getByRole("heading", { level: 2, name: "Kiến trúc DB" })).toBeTruthy();
  expect(container.querySelector("strong")?.textContent).toBe("MySQL");
  expect(container.querySelector("ol")?.querySelectorAll("li")).toHaveLength(2);
  expect(container.querySelector("ul")?.querySelectorAll("li")).toHaveLength(2);
  expect(container.querySelector("pre code")?.textContent).toContain("SELECT 1;");
  expect(screen.getByRole("table")).toBeTruthy();
  expect(screen.getByText("utf8mb4").tagName).toBe("CODE");
});

test("renders safe links with target=_blank and neutralizes unsafe links or raw HTML", () => {
  const md = [
    "[Docs](https://example.com/docs)",
    "",
    "[Bad](javascript:alert(1))",
    "",
    '<script>window.__xss = true;</script>',
  ].join("\n");

  const { container } = render(<MarkdownContent content={md} />);

  const safeLink = screen.getByRole("link", { name: "Docs" });
  expect(safeLink.getAttribute("href")).toBe("https://example.com/docs");
  expect(safeLink.getAttribute("target")).toBe("_blank");
  expect(safeLink.getAttribute("rel")).toBe("noopener noreferrer");

  expect(screen.queryByRole("link", { name: "Bad" })).toBeNull();
  expect(screen.getByText("Bad").tagName).toBe("SPAN");
  expect(container.querySelector("script")).toBeNull();
});
