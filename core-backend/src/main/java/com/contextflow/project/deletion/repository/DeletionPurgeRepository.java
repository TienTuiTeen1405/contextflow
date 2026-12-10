package com.contextflow.project.deletion.repository;

import com.contextflow.project.deletion.dto.DeletionTargetType;
import com.contextflow.project.deletion.repository.DeletionSessionRepository.DeletionSessionRecord;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DeletionPurgeRepository {
    private final JdbcTemplate jdbc;

    public void executeScopeDeletion(DeletionSessionRecord session, List<UUID> stageIds) {
        UUID projectId = session.getProjectId();
        boolean isConversation = session.getTargetType() == DeletionTargetType.CONVERSATION;
        UUID conversationId = isConversation ? session.getTargetId() : null;
        UUID[] stageArr = stageIds.toArray(UUID[]::new);

        List<UUID> chapterIds =
                stageIds.isEmpty()
                        ? List.of()
                        : jdbc.queryForList(
                                "SELECT id FROM contextflow.chapters WHERE project_id = ? AND main_stage_id = ANY(?)",
                                UUID.class,
                                projectId,
                                (Object) stageArr);
        Map<UUID, UUID> summaryToChapter = new HashMap<>();
        if (!stageIds.isEmpty()) {
            jdbc.query(
                    "SELECT id, chapter_id FROM contextflow.chapter_summaries WHERE project_id = ? AND main_stage_id = ANY(?)",
                    rs -> {
                        summaryToChapter.put(
                                rs.getObject("id", UUID.class),
                                rs.getObject("chapter_id", UUID.class));
                    },
                    projectId,
                    (Object) stageArr);
        }
        List<UUID> branchIds =
                stageIds.isEmpty()
                        ? List.of()
                        : jdbc.queryForList(
                                "SELECT id FROM contextflow.sub_branches WHERE project_id = ? AND main_stage_id = ANY(?)",
                                UUID.class,
                                projectId,
                                (Object) stageArr);
        List<UUID> turnIds =
                stageIds.isEmpty()
                        ? List.of()
                        : jdbc.queryForList(
                                "SELECT id FROM contextflow.turns WHERE project_id = ? AND main_stage_id = ANY(?)",
                                UUID.class,
                                projectId,
                                (Object) stageArr);
        List<UUID> originalKbIds = findOriginalKbItems(projectId, conversationId, stageArr);

        softDeleteOriginalKnowledge(projectId, originalKbIds);

        UUID conversationTombstone =
                conversationId != null
                        ? upsertTombstone(
                                projectId, "CONVERSATION", conversationId, "Deleted conversation")
                        : null;
        Map<UUID, UUID> stageTombstones = upsertAll(projectId, "MAIN_STAGE", stageIds);
        Map<UUID, UUID> chapterTombstones = upsertAll(projectId, "CHAPTER", chapterIds);
        Map<UUID, UUID> branchTombstones = upsertAll(projectId, "SUB_BRANCH", branchIds);
        Map<UUID, UUID> turnTombstones = upsertAll(projectId, "TURN", turnIds);
        Map<UUID, UUID> kbTombstones = upsertAll(projectId, "KB_ITEM", originalKbIds);

        markReferencesUnavailable(
                projectId,
                stageTombstones,
                chapterTombstones,
                summaryToChapter,
                branchTombstones,
                turnTombstones,
                kbTombstones);

        purgeProviderSteps(
                projectId,
                conversationTombstone == null ? null : conversationId,
                stageIds,
                branchIds,
                turnIds);

        if (isConversation) {
            jdbc.update(
                    "DELETE FROM contextflow.conversations WHERE project_id = ? AND id = ?",
                    projectId,
                    conversationId);
        } else {
            for (UUID stageId : stageIds) {
                jdbc.update(
                        """
                        UPDATE contextflow.main_stages
                        SET ancestor_stage_ids = array_remove(ancestor_stage_ids, ?)
                        WHERE project_id = ? AND ? = ANY(ancestor_stage_ids)
                        """,
                        stageId,
                        projectId,
                        stageId);
            }
            if (!stageIds.isEmpty()) {
                jdbc.update(
                        "DELETE FROM contextflow.main_stages WHERE project_id = ? AND id = ANY(?)",
                        projectId,
                        (Object) stageArr);
            }
        }
    }

    private List<UUID> findOriginalKbItems(UUID projectId, UUID conversationId, UUID[] stageArr) {
        if (conversationId != null) {
            if (stageArr.length == 0) {
                return jdbc.queryForList(
                        """
                        SELECT id FROM contextflow.knowledge_items
                        WHERE project_id = ? AND is_active = true
                          AND item_type IN ('MAIN_TURN', 'SUB_BRANCH_SELECTION')
                          AND source_conversation_id = ?
                        """,
                        UUID.class,
                        projectId,
                        conversationId);
            }
            return jdbc.queryForList(
                    """
                    SELECT id FROM contextflow.knowledge_items
                    WHERE project_id = ? AND is_active = true
                      AND item_type IN ('MAIN_TURN', 'SUB_BRANCH_SELECTION')
                      AND (source_conversation_id = ? OR source_stage_id = ANY(?))
                    """,
                    UUID.class,
                    projectId,
                    conversationId,
                    (Object) stageArr);
        }
        if (stageArr.length == 0) {
            return List.of();
        }
        return jdbc.queryForList(
                """
                SELECT id FROM contextflow.knowledge_items
                WHERE project_id = ? AND is_active = true
                  AND item_type IN ('MAIN_TURN', 'SUB_BRANCH_SELECTION')
                  AND source_stage_id = ANY(?)
                """,
                UUID.class,
                projectId,
                (Object) stageArr);
    }

    private void softDeleteOriginalKnowledge(UUID projectId, List<UUID> kbIds) {
        if (kbIds.isEmpty()) {
            return;
        }
        UUID[] kbArr = kbIds.toArray(UUID[]::new);
        jdbc.update(
                """
                UPDATE contextflow.knowledge_items
                SET is_active = false, soft_deleted_at = now(), updated_at = now()
                WHERE project_id = ? AND id = ANY(?) AND is_active = true
                """,
                projectId,
                (Object) kbArr);
        jdbc.update(
                """
                UPDATE contextflow.knowledge_chunks
                SET is_active = false
                WHERE project_id = ? AND knowledge_item_id = ANY(?) AND is_active = true
                """,
                projectId,
                (Object) kbArr);
        jdbc.update(
                """
                UPDATE contextflow.embedding_outbox
                SET status = 'CANCELLED', worker_token = NULL, lease_expires_at = NULL,
                    error_category = 'SOURCE_INVALIDATED', last_error_code = 'SCOPE_DELETED',
                    updated_at = now()
                WHERE project_id = ? AND knowledge_item_id = ANY(?) AND status <> 'COMPLETED'
                """,
                projectId,
                (Object) kbArr);
    }

    private void markReferencesUnavailable(
            UUID projectId,
            Map<UUID, UUID> stageTombstones,
            Map<UUID, UUID> chapterTombstones,
            Map<UUID, UUID> summaryToChapter,
            Map<UUID, UUID> branchTombstones,
            Map<UUID, UUID> turnTombstones,
            Map<UUID, UUID> kbTombstones) {
        for (var entry : turnTombstones.entrySet()) {
            UUID turnId = entry.getKey();
            UUID tombId = entry.getValue();
            jdbc.update(
                    "UPDATE contextflow.turn_main_references SET link_status='UNAVAILABLE', tombstone_id=? WHERE project_id=? AND target_turn_id=?",
                    tombId,
                    projectId,
                    turnId);
            jdbc.update(
                    "UPDATE contextflow.turn_quote_references SET link_status='UNAVAILABLE', tombstone_id=? WHERE project_id=? AND source_kind IN ('MAIN_TURN','SUB_BRANCH_TURN') AND source_id=?",
                    tombId,
                    projectId,
                    turnId);
            jdbc.update(
                    "UPDATE contextflow.sot_decision_evidences SET evidence_status='UNAVAILABLE', tombstone_id=? WHERE project_id=? AND evidence_kind IN ('MAIN_TURN','SUB_BRANCH_TURN') AND evidence_source_id=?",
                    tombId,
                    projectId,
                    turnId);
            markContextBoxUnavailable(projectId, "TURN", turnId, tombId);
            jdbc.update(
                    "UPDATE contextflow.knowledge_items SET source_tombstone_id=? WHERE project_id=? AND source_turn_id=?",
                    tombId,
                    projectId,
                    turnId);
        }

        for (var entry : chapterTombstones.entrySet()) {
            UUID chapterId = entry.getKey();
            UUID tombId = entry.getValue();
            jdbc.update(
                    "UPDATE contextflow.turn_main_references SET link_status='UNAVAILABLE', tombstone_id=? WHERE project_id=? AND target_chapter_id=? AND link_status='AVAILABLE'",
                    tombId,
                    projectId,
                    chapterId);
            markContextBoxUnavailable(projectId, "CHAPTER", chapterId, tombId);
        }

        for (var entry : summaryToChapter.entrySet()) {
            UUID tombId = chapterTombstones.get(entry.getValue());
            if (tombId != null) {
                jdbc.update(
                        "UPDATE contextflow.turn_quote_references SET link_status='UNAVAILABLE', tombstone_id=? WHERE project_id=? AND source_kind='CHAPTER_SUMMARY' AND source_id=?",
                        tombId,
                        projectId,
                        entry.getKey());
            }
        }

        for (var entry : stageTombstones.entrySet()) {
            UUID stageId = entry.getKey();
            UUID tombId = entry.getValue();
            jdbc.update(
                    "UPDATE contextflow.turn_main_references SET link_status='UNAVAILABLE', tombstone_id=? WHERE project_id=? AND target_stage_id=? AND link_status='AVAILABLE'",
                    tombId,
                    projectId,
                    stageId);
            markContextBoxUnavailable(projectId, "MAIN_STAGE", stageId, tombId);
        }

        for (var entry : branchTombstones.entrySet()) {
            UUID branchId = entry.getKey();
            UUID tombId = entry.getValue();
            markContextBoxUnavailable(projectId, "SUB_BRANCH", branchId, tombId);
            jdbc.update(
                    "UPDATE contextflow.knowledge_items SET source_tombstone_id=? WHERE project_id=? AND source_branch_id=? AND source_tombstone_id IS NULL",
                    tombId,
                    projectId,
                    branchId);
        }

        for (var entry : kbTombstones.entrySet()) {
            UUID kbId = entry.getKey();
            UUID tombId = entry.getValue();
            jdbc.update(
                    "UPDATE contextflow.turn_quote_references SET link_status='UNAVAILABLE', tombstone_id=? WHERE project_id=? AND source_kind='KB_ITEM' AND source_id=?",
                    tombId,
                    projectId,
                    kbId);
            jdbc.update(
                    "UPDATE contextflow.sot_decision_evidences SET evidence_status='UNAVAILABLE', tombstone_id=? WHERE project_id=? AND evidence_kind='KB_ITEM' AND evidence_source_id=?",
                    tombId,
                    projectId,
                    kbId);
        }
    }

    private void markContextBoxUnavailable(
            UUID projectId, String targetKind, UUID targetId, UUID tombstoneId) {
        jdbc.update(
                """
                UPDATE contextflow.context_box_items
                SET link_status = 'UNAVAILABLE', summary_snippet = '', tombstone_id = ?, updated_at = now()
                WHERE project_id = ? AND target_kind = ? AND target_id = ?
                """,
                tombstoneId,
                projectId,
                targetKind,
                targetId);
    }

    private void purgeProviderSteps(
            UUID projectId,
            UUID conversationId,
            List<UUID> stageIds,
            List<UUID> branchIds,
            List<UUID> turnIds) {
        if (conversationId != null) {
            jdbc.update(
                    "DELETE FROM contextflow.ai_job_provider_steps WHERE project_id = ? AND source_scope_type = 'CONVERSATION' AND source_scope_id = ?",
                    projectId,
                    conversationId);
        }
        deleteStepsByScope(projectId, "MAIN_STAGE", stageIds);
        deleteStepsByScope(projectId, "SUB_BRANCH", branchIds);
        deleteStepsByScope(projectId, "TURN", turnIds);
    }

    private void deleteStepsByScope(UUID projectId, String scopeType, List<UUID> scopeIds) {
        if (scopeIds.isEmpty()) {
            return;
        }
        jdbc.update(
                "DELETE FROM contextflow.ai_job_provider_steps WHERE project_id = ? AND source_scope_type = ? AND source_scope_id = ANY(?)",
                projectId,
                scopeType,
                (Object) scopeIds.toArray(UUID[]::new));
    }

    private Map<UUID, UUID> upsertAll(UUID projectId, String objectType, List<UUID> ids) {
        Map<UUID, UUID> map = new HashMap<>();
        String label = "Deleted " + objectType;
        for (UUID id : ids) {
            map.put(id, upsertTombstone(projectId, objectType, id, label));
        }
        return map;
    }

    private UUID upsertTombstone(
            UUID projectId, String objectType, UUID originalObjectId, String displayLabel) {
        return jdbc.queryForObject(
                """
                INSERT INTO contextflow.tombstones (
                    id, project_id, object_type, original_object_id, display_label
                ) VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (project_id, object_type, original_object_id)
                DO UPDATE SET display_label = EXCLUDED.display_label
                RETURNING id
                """,
                UUID.class,
                UUID.randomUUID(),
                projectId,
                objectType,
                originalObjectId,
                displayLabel);
    }
}
