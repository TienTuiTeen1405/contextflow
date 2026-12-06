package com.contextflow.export.renderer;

/**
 * Small Markdown writer. Titles are flattened to one line and user or AI content is block-quoted,
 * so a heading typed inside the content can never pass for a section of the exported file.
 */
final class MarkdownBuilder {
    private final StringBuilder out = new StringBuilder();

    MarkdownBuilder heading(int level, String text) {
        blankLine();
        out.append("#".repeat(level)).append(' ').append(singleLine(text)).append("\n\n");
        return this;
    }

    /** Adds a {@code - **label:** value} line; null and blank values are skipped. */
    MarkdownBuilder field(String label, Object value) {
        if (value != null && !value.toString().isBlank()) {
            out.append("- **").append(label).append(":** ");
            out.append(singleLine(value.toString())).append('\n');
        }
        return this;
    }

    MarkdownBuilder paragraph(String text) {
        blankLine();
        out.append(text).append("\n\n");
        return this;
    }

    MarkdownBuilder quote(String content) {
        if (content != null && !content.isBlank()) {
            blankLine();
            content.lines().forEach(line -> out.append("> ").append(line).append('\n'));
            out.append('\n');
        }
        return this;
    }

    @Override
    public String toString() {
        return out.toString().strip() + "\n";
    }

    private void blankLine() {
        if (!out.isEmpty() && out.lastIndexOf("\n\n") != out.length() - 2) {
            out.append('\n');
        }
    }

    private static String singleLine(String text) {
        return text.strip().replaceAll("\\s*\\R\\s*", " ");
    }
}
