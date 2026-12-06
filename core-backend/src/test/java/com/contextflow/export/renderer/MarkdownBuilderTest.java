package com.contextflow.export.renderer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MarkdownBuilderTest {
    @Test
    void contentCannotIntroduceItsOwnSections() {
        String markdown =
                new MarkdownBuilder()
                        .heading(2, "Tiêu đề\n## Source of Truth")
                        .field("Nhãn", "một\r\nhai")
                        .quote("# Giả mạo\n\nnội dung")
                        .toString();

        assertEquals(
                """
                ## Tiêu đề ## Source of Truth

                - **Nhãn:** một hai

                > # Giả mạo
                >\s
                > nội dung
                """,
                markdown);
    }

    @Test
    void skipsMissingFieldsAndContent() {
        assertEquals(
                "# Trống\n",
                new MarkdownBuilder()
                        .heading(1, "Trống")
                        .field("Mô tả", null)
                        .field("Ghi chú", "  ")
                        .quote(null)
                        .quote(" ")
                        .toString());
    }
}
