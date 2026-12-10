package com.contextflow.support;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/** Shared PostgreSQL 16 test seed helpers for integration tests across M1-M3. */
public final class Pg16TestFixtures {
    private Pg16TestFixtures() {}

    public static void ensureUser(
            JdbcTemplate jdbc, UUID userId, String email, String displayName) {
        jdbc.update(
                """
                INSERT INTO contextflow.users (id, email, display_name)
                VALUES (?, ?, ?)
                ON CONFLICT (id) DO NOTHING
                """,
                userId,
                email,
                displayName);
    }

    public static UUID insertProject(
            JdbcTemplate jdbc, UUID ownerUserId, String name, String status) {
        UUID projectId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.projects (id, owner_user_id, name, status)
                VALUES (?, ?, ?, ?)
                """,
                projectId,
                ownerUserId,
                name,
                status);
        return projectId;
    }

    public static UUID insertIndexGeneration(JdbcTemplate jdbc, UUID projectId, String status) {
        UUID generationId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.index_generations (
                    id, project_id, embedding_model, output_dimensionality, status
                ) VALUES (?, ?, 'gemini-embedding-2', 1536, ?)
                """,
                generationId,
                projectId,
                status);
        return generationId;
    }

    public static UUID insertConversation(JdbcTemplate jdbc, UUID projectId, String title) {
        UUID conversationId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.conversations (id, project_id, title)
                VALUES (?, ?, ?)
                """,
                conversationId,
                projectId,
                title);
        return conversationId;
    }

    public static UUID insertMainStage(
            JdbcTemplate jdbc, UUID projectId, UUID conversationId, int stageOrder, String title) {
        UUID stageId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.main_stages (id, project_id, conversation_id, stage_order, title)
                VALUES (?, ?, ?, ?, ?)
                """,
                stageId,
                projectId,
                conversationId,
                stageOrder,
                title);
        return stageId;
    }

    public static UUID insertSubBranch(
            JdbcTemplate jdbc,
            UUID projectId,
            UUID conversationId,
            UUID mainStageId,
            UUID anchorTurnId,
            String title) {
        UUID branchId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.sub_branches (
                    id, project_id, conversation_id, main_stage_id, anchor_turn_id, title
                ) VALUES (?, ?, ?, ?, ?, ?)
                """,
                branchId,
                projectId,
                conversationId,
                mainStageId,
                anchorTurnId,
                title);
        return branchId;
    }

    public static UUID insertTurn(
            JdbcTemplate jdbc,
            UUID ownerUserId,
            UUID projectId,
            UUID conversationId,
            UUID mainStageId,
            UUID subBranchId,
            long sequenceNo,
            String userText,
            String assistantText) {
        UUID requestId = UUID.randomUUID();
        String routeKind = subBranchId == null ? "MAIN" : "SUB_BRANCH";
        UUID routeId = subBranchId == null ? mainStageId : subBranchId;
        jdbc.update(
                """
                INSERT INTO contextflow.ai_requests (
                    id, user_id, project_id, conversation_id, main_stage_id, sub_branch_id,
                    route_kind, route_id, idempotency_key, payload_hash, correlation_id,
                    status, finished_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'COMPLETED', now())
                """,
                requestId,
                ownerUserId,
                projectId,
                conversationId,
                mainStageId,
                subBranchId,
                routeKind,
                routeId,
                "fixture-" + requestId,
                sha256(requestId.toString()),
                UUID.randomUUID());

        UUID turnId = UUID.randomUUID();
        String userBlocksJson =
                "[{\"type\":\"TEXT\",\"text\":\""
                        + userText.replace("\\", "\\\\").replace("\"", "\\\"")
                        + "\"}]";
        jdbc.update(
                """
                INSERT INTO contextflow.turns (
                    id, project_id, conversation_id, main_stage_id, sub_branch_id,
                    request_id, sequence_no, user_content_blocks, assistant_text
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?)
                """,
                turnId,
                projectId,
                conversationId,
                mainStageId,
                subBranchId,
                requestId,
                sequenceNo,
                userBlocksJson,
                assistantText);
        return turnId;
    }

    public static UUID insertKnowledgeItem(
            JdbcTemplate jdbc,
            UUID projectId,
            String itemType,
            String title,
            String content,
            boolean isActive) {
        UUID itemId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.knowledge_items (
                    id, project_id, item_type, title, content, is_active, soft_deleted_at
                ) VALUES (?, ?, ?, ?, ?, ?, CASE WHEN ? THEN NULL ELSE now() END)
                """,
                itemId,
                projectId,
                itemType,
                title,
                content,
                isActive,
                isActive);
        return itemId;
    }

    public static UUID insertTombstone(
            JdbcTemplate jdbc,
            UUID projectId,
            String objectType,
            UUID originalObjectId,
            String displayLabel) {
        UUID tombstoneId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.tombstones (
                    id, project_id, object_type, original_object_id, display_label
                ) VALUES (?, ?, ?, ?, ?)
                """,
                tombstoneId,
                projectId,
                objectType,
                originalObjectId,
                displayLabel);
        return tombstoneId;
    }

    public static UUID insertTurnQuoteReference(
            JdbcTemplate jdbc,
            UUID projectId,
            UUID conversationId,
            UUID turnId,
            String sourceKind,
            UUID sourceId,
            String snapshotText,
            boolean excludeFromAutoKb,
            String linkStatus,
            UUID tombstoneId) {
        UUID quoteRefId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.turn_quote_references (
                    id, project_id, conversation_id, turn_id, source_kind, source_id,
                    source_revision, locator, content_hash, snapshot_text,
                    exclude_from_auto_kb, link_status, tombstone_id
                ) VALUES (?, ?, ?, ?, ?, ?, '1', '{"startOffset":0,"endOffset":10}'::jsonb, ?, ?, ?, ?, ?)
                """,
                quoteRefId,
                projectId,
                conversationId,
                turnId,
                sourceKind,
                sourceId,
                sha256(snapshotText),
                snapshotText,
                excludeFromAutoKb,
                linkStatus,
                tombstoneId);
        return quoteRefId;
    }

    public static UUID insertChapter(
            JdbcTemplate jdbc,
            UUID projectId,
            UUID conversationId,
            UUID mainStageId,
            int displayOrder,
            String title,
            Long startSeq,
            Long endSeq) {
        UUID chapterId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.chapters (
                    id, project_id, conversation_id, main_stage_id, title,
                    display_order, start_sequence_no, end_sequence_no
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                chapterId,
                projectId,
                conversationId,
                mainStageId,
                title,
                displayOrder,
                startSeq,
                endSeq);
        return chapterId;
    }

    public static UUID insertChapterSummary(
            JdbcTemplate jdbc,
            UUID projectId,
            UUID conversationId,
            UUID mainStageId,
            UUID chapterId,
            int version,
            String summaryText,
            String approvalStatus,
            UUID approvedByUserId) {
        UUID summaryId = UUID.randomUUID();
        boolean approved =
                "USER_APPROVED".equals(approvalStatus) || "USER_EDITED".equals(approvalStatus);
        jdbc.update(
                """
                INSERT INTO contextflow.chapter_summaries (
                    id, project_id, conversation_id, main_stage_id, chapter_id,
                    version, summary_text, approval_status, source_revision_snapshot,
                    approved_by_user_id, approved_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1, ?, CASE WHEN ? THEN now() ELSE NULL END)
                """,
                summaryId,
                projectId,
                conversationId,
                mainStageId,
                chapterId,
                version,
                summaryText,
                approvalStatus,
                approved ? approvedByUserId : null,
                approved);
        return summaryId;
    }

    public static UUID insertContextBoxItem(
            JdbcTemplate jdbc,
            UUID projectId,
            UUID conversationId,
            String targetKind,
            UUID targetId,
            String summarySnippet,
            String linkStatus,
            UUID tombstoneId) {
        UUID itemId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.context_box_items (
                    id, project_id, conversation_id, target_kind, target_id,
                    summary_snippet, link_status, tombstone_id
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                itemId,
                projectId,
                conversationId,
                targetKind,
                targetId,
                summarySnippet,
                linkStatus,
                tombstoneId);
        return itemId;
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
