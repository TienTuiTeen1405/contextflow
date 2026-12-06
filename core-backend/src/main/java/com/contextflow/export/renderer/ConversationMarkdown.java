package com.contextflow.export.renderer;

import com.contextflow.conversation.dto.ContentBlockResponse;
import com.contextflow.conversation.dto.ContentBlockType;
import com.contextflow.export.dto.ChapterExport;
import com.contextflow.export.dto.ConversationDocument;
import com.contextflow.export.dto.MainReferenceExport;
import com.contextflow.export.dto.QuoteExport;
import com.contextflow.export.dto.StageExport;
import com.contextflow.export.dto.SubBranchExport;
import com.contextflow.export.dto.TurnExport;
import java.util.List;
import java.util.stream.Collectors;

/** Conversation layout: Main Stage, then its chapters, Turns and Sub-Branches in order. */
final class ConversationMarkdown {
    private ConversationMarkdown() {}

    static void write(MarkdownBuilder md, ConversationDocument document) {
        md.heading(1, "Hội thoại: " + document.getConversation().getTitle());
        md.field("Dự án", document.getProject().getName());
        md.field("Trạng thái", document.getConversation().getStatus());
        md.field("Thời điểm xuất", document.getExportedAt());
        document.getStages().forEach(stage -> writeStage(md, stage));
    }

    private static void writeStage(MarkdownBuilder md, StageExport stage) {
        md.heading(2, stage.getTitle());
        for (ChapterExport chapter : stage.getChapters()) {
            md.field("Chương " + chapter.getDisplayOrder(), chapterLabel(chapter));
            md.quote(chapter.getApprovedSummary());
        }
        stage.getTurns().forEach(turn -> writeTurn(md, 3, turn));
        for (SubBranchExport branch : stage.getSubBranches()) {
            md.heading(3, "Nhánh phụ: " + branch.getTitle());
            stage.getTurns().stream()
                    .filter(turn -> turn.getId().equals(branch.getAnchorTurnId()))
                    .findFirst()
                    .ifPresent(anchor -> md.field("Rẽ từ", "Turn #" + anchor.getSequenceNo()));
            branch.getTurns().forEach(turn -> writeTurn(md, 4, turn));
        }
    }

    private static String chapterLabel(ChapterExport chapter) {
        return chapter.getStartSequenceNo() == null
                ? chapter.getTitle()
                : "%s (Turn #%d–#%d)"
                        .formatted(
                                chapter.getTitle(),
                                chapter.getStartSequenceNo(),
                                chapter.getEndSequenceNo());
    }

    private static void writeTurn(MarkdownBuilder md, int level, TurnExport turn) {
        md.heading(level, "Turn #" + turn.getSequenceNo());
        for (MainReferenceExport reference : turn.getMainReferences()) {
            md.field(
                    "@Main",
                    reference.getDisplayLabel()
                            + " — "
                            + ProjectArchiveMarkdown.source(reference.getLinkStatus(), null));
        }
        md.paragraph("**Người dùng:**");
        md.quote(userText(turn));
        for (int i = 0; i < turn.getQuotes().size(); i++) {
            QuoteExport quote = turn.getQuotes().get(i);
            md.paragraph(
                    "**Trích dẫn %d** — %s"
                            .formatted(
                                    i + 1,
                                    ProjectArchiveMarkdown.source(
                                            quote.getLinkStatus(), quote.getSourceTombstone())));
            md.quote(quote.getSnapshotText());
        }
        md.paragraph("**Trợ lý:**");
        md.quote(turn.getAssistantText());
    }

    /** Joins the user's blocks, showing each quote as the number of its snapshot below. */
    private static String userText(TurnExport turn) {
        List<String> quoteIds =
                turn.getQuotes().stream().map(quote -> quote.getQuoteRefId().toString()).toList();
        return turn.getUserContentBlocks().stream()
                .map(block ->
                        block.getType() == ContentBlockType.TEXT
                                ? block.getText()
                                : quoteLabel(block, quoteIds))
                .collect(Collectors.joining());
    }

    private static String quoteLabel(ContentBlockResponse block, List<String> quoteIds) {
        int index = quoteIds.indexOf(block.getQuoteRefId());
        return index < 0 ? "[Trích dẫn]" : "[Trích dẫn " + (index + 1) + "]";
    }
}
