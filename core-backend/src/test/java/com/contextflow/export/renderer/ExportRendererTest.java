package com.contextflow.export.renderer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.contextflow.conversation.dto.ContentBlockResponse;
import com.contextflow.export.dto.ChapterExport;
import com.contextflow.export.dto.ConversationDocument;
import com.contextflow.export.dto.ConversationExport;
import com.contextflow.export.dto.ExportDocument;
import com.contextflow.export.dto.ExportFormat;
import com.contextflow.export.dto.PersonalIntelligenceDocument;
import com.contextflow.export.dto.ProjectExport;
import com.contextflow.export.dto.QuoteExport;
import com.contextflow.export.dto.SkillExport;
import com.contextflow.export.dto.StageExport;
import com.contextflow.export.dto.SubBranchExport;
import com.contextflow.export.dto.TombstoneExport;
import com.contextflow.export.dto.TurnExport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExportRendererTest {
    private static final Instant EXPORTED_AT = Instant.parse("2026-12-04T00:00:00Z");

    private final ObjectMapper mapper =
            JsonMapper.builder()
                    .addModule(new JavaTimeModule())
                    .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                    .build();
    private final ExportRenderer renderer = new ExportRenderer(mapper);

    @Test
    void conversationMarkdownKeepsOrderQuotesAndDeletedSources() {
        String markdown = render(conversation(), ExportFormat.MARKDOWN);

        assertInOrder(
                markdown,
                "# Hội thoại: Thiết kế",
                "## Main 1",
                "- **Chương 1:** Mở đầu (Turn #1–#1)",
                "> Đã chốt phạm vi.",
                "### Turn #1",
                "> So sánh [Trích dẫn 1] giúp mình.",
                "**Trích dẫn 1** — ⚠ nguồn \"Main 0\" đã bị xóa (UNAVAILABLE)",
                "> Đoạn đã trích.",
                "**Trợ lý:**",
                "> Trả lời chính.",
                "### Nhánh phụ: Phương án B",
                "- **Rẽ từ:** Turn #1",
                "#### Turn #1",
                "> Trả lời nhánh.");
    }

    @Test
    void jsonAndMarkdownMaskPastedProviderKeys() throws Exception {
        PersonalIntelligenceDocument document =
                PersonalIntelligenceDocument.builder()
                        .exportVersion(ExportDocument.VERSION)
                        .exportedAt(EXPORTED_AT)
                        .personalProfileText("Khóa của tôi\nsk-proj-0123456789abcdefghij")
                        .personalSkills(
                                List.of(
                                        SkillExport.builder()
                                                .name("Kỹ năng")
                                                .content("AIzaSyFake0123456789")
                                                .enabled(true)
                                                .build()))
                        .build();

        JsonNode json = mapper.readTree(render(document, ExportFormat.JSON));
        assertEquals("1.0", json.get("exportVersion").asText());
        assertEquals("2026-12-04T00:00:00Z", json.get("exportedAt").asText());
        assertEquals("Khóa của tôi\n[REDACTED]", json.get("personalProfileText").asText());
        assertEquals("[REDACTED]", json.at("/personalSkills/0/content").asText());
        assertTrue(json.at("/personalSkills/0/isEnabled").asBoolean());

        String markdown = render(document, ExportFormat.MARKDOWN);
        assertFalse(markdown.contains("AIza") || markdown.contains("sk-proj"));
    }

    private String render(ExportDocument document, ExportFormat format) {
        return new String(renderer.render(document, format), StandardCharsets.UTF_8);
    }

    private static ConversationDocument conversation() {
        UUID quoteId = UUID.randomUUID();
        TurnExport mainTurn =
                turn(
                        List.of(
                                ContentBlockResponse.text("So sánh "),
                                ContentBlockResponse.quoteRef(quoteId.toString()),
                                ContentBlockResponse.text(" giúp mình.")),
                        List.of(
                                new QuoteExport(
                                        quoteId,
                                        "MAIN_TURN",
                                        "Đoạn đã trích.",
                                        "UNAVAILABLE",
                                        new TombstoneExport("MAIN_STAGE", "Main 0", EXPORTED_AT))),
                        "Trả lời chính.");
        TurnExport branchTurn =
                turn(List.of(ContentBlockResponse.text("Thử?")), List.of(), "Trả lời nhánh.");
        StageExport stage =
                StageExport.builder()
                        .title("Main 1")
                        .chapters(
                                List.of(
                                        ChapterExport.builder()
                                                .title("Mở đầu")
                                                .displayOrder(1)
                                                .startSequenceNo(1L)
                                                .endSequenceNo(1L)
                                                .approvedSummary("Đã chốt phạm vi.")
                                                .build()))
                        .turns(List.of(mainTurn))
                        .subBranches(
                                List.of(
                                        SubBranchExport.builder()
                                                .title("Phương án B")
                                                .anchorTurnId(mainTurn.getId())
                                                .turns(List.of(branchTurn))
                                                .build()))
                        .build();
        return ConversationDocument.builder()
                .exportVersion(ExportDocument.VERSION)
                .exportedAt(EXPORTED_AT)
                .project(new ProjectExport(UUID.randomUUID(), "Dự án", null))
                .conversation(
                        ConversationExport.builder().title("Thiết kế").status("ACTIVE").build())
                .stages(List.of(stage))
                .build();
    }

    private static TurnExport turn(
            List<ContentBlockResponse> blocks, List<QuoteExport> quotes, String assistantText) {
        return TurnExport.builder()
                .id(UUID.randomUUID())
                .sequenceNo(1)
                .userContentBlocks(blocks)
                .quotes(quotes)
                .mainReferences(List.of())
                .assistantText(assistantText)
                .build();
    }

    private static void assertInOrder(String text, String... parts) {
        int from = 0;
        for (String part : parts) {
            int index = text.indexOf(part, from);
            assertTrue(index >= 0, () -> "Missing or out of order: " + part + "\n" + text);
            from = index + part.length();
        }
    }
}
