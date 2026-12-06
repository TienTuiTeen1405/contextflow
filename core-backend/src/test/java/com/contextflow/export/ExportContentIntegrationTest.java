package com.contextflow.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.contextflow.support.Pg16TestFixtures;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** What each scope contains, and what must never reach an exported file. */
class ExportContentIntegrationTest extends ExportIntegrationTestSupport {
    private static final String HIDDEN = "KHONG-DUOC-XUAT";

    private UUID conversationId;
    private UUID stageId;
    private UUID turnId;

    ExportContentIntegrationTest(MockMvc mvc, JdbcTemplate jdbc, ObjectMapper json) {
        super(mvc, jdbc, json);
    }

    @BeforeEach
    void seedConversationAndSecrets() {
        conversationId = Pg16TestFixtures.insertConversation(jdbc, projectId, "Thiết kế CSDL");
        stageId = Pg16TestFixtures.insertMainStage(jdbc, projectId, conversationId, 1, "Main 1");
        turnId = turn(stageId, null, 1, "Chọn CSDL nào?", "Dùng PostgreSQL.");
        jdbc.update(
                """
                UPDATE contextflow.users
                SET password_hash = ?, personal_profile_text = 'Lập trình viên Java',
                    personal_instructions = 'Trả lời ngắn gọn'
                WHERE id = ?
                """,
                HIDDEN,
                DEMO_USER);
        byte[] secret = HIDDEN.getBytes(StandardCharsets.UTF_8);
        jdbc.update(
                """
                INSERT INTO contextflow.ai_credentials (
                    id, owner_scope, owner_user_id, credential_version, status, masked_label,
                    encrypted_secret, wrapped_dek, kek_version, declared_tier
                ) VALUES (?, 'USER', ?, 1, 'ACTIVE', ?, ?, ?, 'v1', 'PAID')
                """,
                UUID.randomUUID(),
                DEMO_USER,
                HIDDEN,
                secret,
                secret);
        insertRawModelSteps();
    }

    @AfterEach
    void removeUserData() {
        jdbc.update("DELETE FROM contextflow.ai_credentials");
        jdbc.update("DELETE FROM contextflow.personal_skills");
        jdbc.update(
                """
                UPDATE contextflow.users
                SET password_hash = NULL, personal_profile_text = NULL, personal_instructions = NULL
                WHERE id = ?
                """,
                DEMO_USER);
    }

    @Test
    void projectArchiveSeparatesKnowledgeFromDecisionsAndDropsDeletedOnes() throws Exception {
        UUID liveItem = knowledgeItem("Ghi chú CSDL", "PostgreSQL 16 là CSDL chính.", true);
        knowledgeItem(HIDDEN, HIDDEN, false);
        UUID orphanItem = knowledgeItem("Ghi chú cũ", "Giữ lại từ Main đã xóa.", true);
        UUID tombstone =
                Pg16TestFixtures.insertTombstone(
                        jdbc, projectId, "MAIN_STAGE", UUID.randomUUID(), "Main 0");
        jdbc.update(
                "UPDATE contextflow.knowledge_items SET source_tombstone_id = ? WHERE id = ?",
                tombstone,
                orphanItem);
        UUID oldDecision = decision("Dùng MySQL", "SUPERSEDED", null);
        UUID newDecision = decision("Dùng PostgreSQL", "ACTIVE", oldDecision);
        decision(HIDDEN, "REVOKED", null);
        jdbc.update(
                """
                INSERT INTO contextflow.sot_decision_evidences (
                    id, project_id, decision_id, evidence_kind, evidence_source_id,
                    display_label, evidence_status
                ) VALUES (?, ?, ?, 'MAIN_TURN', ?, 'Turn #4', 'UNAVAILABLE')
                """,
                UUID.randomUUID(),
                projectId,
                newDecision,
                UUID.randomUUID());

        String raw = exportContent("PROJECT_ARCHIVE", "JSON", projectId, null);
        assertNothingHidden(raw);
        JsonNode archive = json.readTree(raw);
        assertEquals("1.0", archive.get("exportVersion").asText());
        assertEquals("Dự án demo", archive.at("/project/name").asText());

        JsonNode knowledge = archive.get("project_knowledge_base");
        assertEquals(2, knowledge.size());
        JsonNode live = byId(knowledge, liveItem);
        assertEquals("AVAILABLE", live.get("sourceLinkStatus").asText());
        assertEquals("ACTIVE", live.get("status").asText());
        JsonNode orphan = byId(knowledge, orphanItem);
        assertEquals("UNAVAILABLE", orphan.get("sourceLinkStatus").asText());
        assertEquals("Main 0", orphan.at("/sourceTombstone/displayLabel").asText());

        JsonNode decisions = archive.get("source_of_truth");
        assertEquals(2, decisions.size());
        JsonNode current = byId(decisions, newDecision);
        assertEquals(oldDecision.toString(), current.get("supersedesDecisionId").asText());
        assertEquals("UNAVAILABLE", current.at("/evidences/0/evidenceStatus").asText());
        assertEquals(
                newDecision.toString(),
                byId(decisions, oldDecision).get("supersededByDecisionId").asText());

        String markdown = exportContent("PROJECT_ARCHIVE", "MARKDOWN", projectId, null);
        assertNothingHidden(markdown);
        int knowledgeSection = markdown.indexOf("## Project Knowledge Base");
        int decisionSection = markdown.indexOf("## Source of Truth");
        assertTrue(knowledgeSection > 0 && decisionSection > knowledgeSection);
        assertTrue(markdown.indexOf("### Ghi chú CSDL") < decisionSection);
        assertTrue(markdown.indexOf("### [Hiện hành] Dùng PostgreSQL") > decisionSection);
        assertTrue(markdown.indexOf("### [Đã thay thế] Dùng MySQL") > decisionSection);
    }

    @Test
    void conversationKeepsStructureAndSkipsDeletingParts() throws Exception {
        UUID secondStage =
                Pg16TestFixtures.insertMainStage(jdbc, projectId, conversationId, 2, "Main 2");
        turn(secondStage, null, 1, "Tiếp theo?", "Viết API.");
        UUID deletingStage =
                Pg16TestFixtures.insertMainStage(jdbc, projectId, conversationId, 3, HIDDEN);
        turn(deletingStage, null, 1, HIDDEN, HIDDEN);
        jdbc.update(
                "UPDATE contextflow.main_stages SET status = 'DELETING' WHERE id = ?",
                deletingStage);
        turn(stageId, null, 2, "Còn cache?", "Dùng Redis.");
        Pg16TestFixtures.insertChapter(
                jdbc, projectId, conversationId, stageId, 1, "Lựa chọn", 1L, 2L);
        UUID branch = branch("Thử MongoDB");
        turn(stageId, branch, 1, "MongoDB thì sao?", "Không cần.");
        UUID deletingBranch = branch(HIDDEN);
        turn(stageId, deletingBranch, 1, HIDDEN, HIDDEN);
        jdbc.update(
                "UPDATE contextflow.sub_branches SET status = 'DELETING' WHERE id = ?",
                deletingBranch);
        Pg16TestFixtures.insertTurnQuoteReference(
                jdbc,
                projectId,
                conversationId,
                turnId,
                "MAIN_TURN",
                UUID.randomUUID(),
                "Đoạn trích",
                false,
                "AVAILABLE",
                null);

        String raw = exportContent("CONVERSATION", "JSON", projectId, conversationId);
        assertNothingHidden(raw);
        JsonNode stages = json.readTree(raw).get("stages");
        assertEquals(
                List.of("Main 1", "Main 2"),
                stages.findValuesAsText("title").stream()
                        .filter(title -> title.startsWith("Main"))
                        .toList());
        JsonNode first = stages.get(0);
        assertEquals("Dùng PostgreSQL.", first.at("/turns/0/assistantText").asText());
        assertEquals("Dùng Redis.", first.at("/turns/1/assistantText").asText());
        assertEquals("Chọn CSDL nào?", first.at("/turns/0/userContentBlocks/0/text").asText());
        assertEquals("Đoạn trích", first.at("/turns/0/quotes/0/snapshotText").asText());
        assertEquals("Lựa chọn", first.at("/chapters/0/title").asText());
        assertEquals(1, first.get("subBranches").size());
        assertEquals("Không cần.", first.at("/subBranches/0/turns/0/assistantText").asText());

        String markdown = exportContent("CONVERSATION", "MARKDOWN", projectId, conversationId);
        assertNothingHidden(markdown);
        assertTrue(markdown.indexOf("> Dùng PostgreSQL.") < markdown.indexOf("> Dùng Redis."));
        assertTrue(markdown.indexOf("### Nhánh phụ: Thử MongoDB") < markdown.indexOf("## Main 2"));
    }

    @Test
    void conversationExportsCurrentApprovedSummaryAndOmitsStaleOnes() throws Exception {
        UUID staleChapter =
                Pg16TestFixtures.insertChapter(
                        jdbc, projectId, conversationId, stageId, 1, "Chương cũ", 1L, 1L);
        Pg16TestFixtures.insertChapterSummary(
                jdbc,
                projectId,
                conversationId,
                stageId,
                staleChapter,
                1,
                HIDDEN,
                "USER_APPROVED",
                DEMO_USER);
        jdbc.update(
                "UPDATE contextflow.chapters SET source_revision = 2 WHERE id = ?", staleChapter);

        UUID secondStage =
                Pg16TestFixtures.insertMainStage(jdbc, projectId, conversationId, 2, "Main 2");
        turn(secondStage, null, 1, "Tiếp theo?", "Viết kiểm thử.");
        UUID currentChapter =
                Pg16TestFixtures.insertChapter(
                        jdbc,
                        projectId,
                        conversationId,
                        secondStage,
                        1,
                        "Chương hiện hành",
                        1L,
                        1L);
        UUID currentSummary =
                Pg16TestFixtures.insertChapterSummary(
                        jdbc,
                        projectId,
                        conversationId,
                        secondStage,
                        currentChapter,
                        1,
                        "Tóm tắt chương hiện hành",
                        "USER_APPROVED",
                        DEMO_USER);
        jdbc.update(
                "UPDATE contextflow.chapters SET source_revision = 2 WHERE id = ?", currentChapter);
        jdbc.update(
                "UPDATE contextflow.chapter_summaries SET source_revision_snapshot = 2 WHERE id = ?",
                currentSummary);

        String raw = exportContent("CONVERSATION", "JSON", projectId, conversationId);
        assertNothingHidden(raw);
        JsonNode stages = json.readTree(raw).get("stages");
        assertTrue(stages.get(0).at("/chapters/0/approvedSummary").isNull());
        assertEquals(
                "Tóm tắt chương hiện hành",
                stages.get(1).at("/chapters/0/approvedSummary").asText());

        String markdown = exportContent("CONVERSATION", "MARKDOWN", projectId, conversationId);
        assertNothingHidden(markdown);
        assertTrue(markdown.contains("Tóm tắt chương hiện hành"));
    }

    @Test
    void personalIntelligenceAndProjectConfigurationExportInBothFormats() throws Exception {
        jdbc.update(
                """
                INSERT INTO contextflow.personal_skills (id, user_id, name, content, is_enabled)
                VALUES (?, ?, 'Tiếng Việt', 'Luôn trả lời tiếng Việt', false)
                """,
                UUID.randomUUID(),
                DEMO_USER);
        jdbc.update(
                """
                INSERT INTO contextflow.project_rules (id, project_id, name, content)
                VALUES (?, ?, 'Định dạng', 'Dùng Spotless')
                """,
                UUID.randomUUID(),
                projectId);

        String personalRaw = exportContent("PERSONAL_INTELLIGENCE", "JSON", null, null);
        JsonNode personal = json.readTree(personalRaw);
        assertEquals("Lập trình viên Java", personal.get("personalProfileText").asText());
        assertFalse(personal.at("/personalSkills/0/isEnabled").asBoolean(true));
        String personalMarkdown = exportContent("PERSONAL_INTELLIGENCE", "MARKDOWN", null, null);
        assertTrue(personalMarkdown.contains("> Luôn trả lời tiếng Việt"));

        String configurationRaw = exportContent("PROJECT_CONFIGURATION", "JSON", projectId, null);
        assertEquals(
                "Dùng Spotless", json.readTree(configurationRaw).at("/rules/0/content").asText());
        String configurationMarkdown =
                exportContent("PROJECT_CONFIGURATION", "MARKDOWN", projectId, null);
        assertTrue(configurationMarkdown.contains("### Định dạng"));

        for (String file :
                List.of(personalRaw, personalMarkdown, configurationRaw, configurationMarkdown)) {
            assertNothingHidden(file);
        }
    }

    private static void assertNothingHidden(String file) {
        assertFalse(file.contains(HIDDEN), file);
    }

    private static JsonNode byId(JsonNode items, UUID id) {
        for (JsonNode item : items) {
            if (id.toString().equals(item.get("id").asText())) {
                return item;
            }
        }
        throw new AssertionError("Missing item " + id + " in " + items);
    }

    private UUID knowledgeItem(String title, String content, boolean active) {
        return Pg16TestFixtures.insertKnowledgeItem(
                jdbc, projectId, "CONDENSED_CONTEXT_NOTE", title, content, active);
    }

    private UUID decision(String title, String decisionStatus, UUID supersedes) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.sot_decisions (
                    id, project_id, title, scope_description, decision_content, status,
                    supersedes_decision_id, confirmed_by_user_id
                ) VALUES (?, ?, ?, 'Lưu trữ', ?, ?, ?, ?)
                """,
                id,
                projectId,
                title,
                title,
                decisionStatus,
                supersedes,
                DEMO_USER);
        return id;
    }

    private UUID turn(UUID stage, UUID branch, long sequenceNo, String user, String assistant) {
        return Pg16TestFixtures.insertTurn(
                jdbc,
                DEMO_USER,
                projectId,
                conversationId,
                stage,
                branch,
                sequenceNo,
                user,
                assistant);
    }

    private UUID branch(String title) {
        return Pg16TestFixtures.insertSubBranch(
                jdbc, projectId, conversationId, stageId, turnId, title);
    }

    /** Provider steps ("thought") of the seeded Turn, which exports must never include. */
    private void insertRawModelSteps() {
        UUID epochId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.continuity_epochs (
                    id, project_id, conversation_id, main_stage_id, route_kind, route_id,
                    epoch_no, status, provider, api_interface, model, compatibility_key
                ) VALUES (?, ?, ?, ?, 'MAIN', ?, 1, 'ACTIVE', 'MOCK', 'INTERACTIONS', 'mock', ?)
                """,
                epochId,
                projectId,
                conversationId,
                stageId,
                stageId,
                new byte[32]);
        jdbc.update(
                """
                INSERT INTO contextflow.continuity_turn_entries (
                    project_id, conversation_id, epoch_id, ordinal, turn_id, native_output_steps
                ) VALUES (?, ?, ?, 1, ?, ?::json)
                """,
                projectId,
                conversationId,
                epochId,
                turnId,
                "[{\"type\":\"thought\",\"text\":\"" + HIDDEN + "\"}]");
    }
}
