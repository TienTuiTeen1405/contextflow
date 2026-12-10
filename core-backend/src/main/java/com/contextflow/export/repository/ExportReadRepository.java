package com.contextflow.export.repository;

import com.contextflow.conversation.mapper.TurnPayloadConverter;
import com.contextflow.export.dto.ChapterExport;
import com.contextflow.export.dto.ConversationExport;
import com.contextflow.export.dto.MainReferenceExport;
import com.contextflow.export.dto.QuoteExport;
import com.contextflow.export.dto.StageExport;
import com.contextflow.export.dto.SubBranchExport;
import com.contextflow.export.dto.TombstoneExport;
import com.contextflow.export.dto.TurnExport;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * Read-only queries for a whole conversation tree. Every query is scoped by project, lists its
 * columns explicitly, and skips conversations, stages and branches that are being deleted.
 */
@Repository
@RequiredArgsConstructor
public class ExportReadRepository {
    private final JdbcTemplate jdbc;
    private final TurnPayloadConverter payloadConverter;

    public Map<UUID, TombstoneExport> findTombstones(UUID projectId) {
        Map<UUID, TombstoneExport> tombstones = new HashMap<>();
        jdbc.query(
                """
                SELECT id, object_type, display_label, deleted_at
                FROM contextflow.tombstones
                WHERE project_id = ?
                """,
                rs -> {
                    tombstones.put(
                            uuid(rs, "id"),
                            new TombstoneExport(
                                    rs.getString("object_type"),
                                    rs.getString("display_label"),
                                    instant(rs, "deleted_at")));
                },
                projectId);
        return tombstones;
    }

    public Optional<ConversationExport> findConversation(UUID projectId, UUID conversationId) {
        return jdbc
                .query(
                        """
                        SELECT id, title, status, created_at, updated_at
                        FROM contextflow.conversations
                        WHERE project_id = ? AND id = ? AND status <> 'DELETING'
                        """,
                        (rs, index) ->
                                new ConversationExport(
                                        uuid(rs, "id"),
                                        rs.getString("title"),
                                        rs.getString("status"),
                                        instant(rs, "created_at"),
                                        instant(rs, "updated_at")),
                        projectId,
                        conversationId)
                .stream()
                .findFirst();
    }

    /** Main Stages in order, each with its chapters, main Turns and Sub-Branches. */
    public List<StageExport> findStages(
            UUID projectId, UUID conversationId, Map<UUID, TombstoneExport> tombstones) {
        Map<UUID, List<TurnExport>> turnsByRoute =
                findTurnsByRoute(projectId, conversationId, tombstones);
        Map<UUID, List<ChapterExport>> chaptersByStage =
                findChaptersByStage(projectId, conversationId);
        Map<UUID, List<SubBranchExport>> branchesByStage =
                findSubBranchesByStage(projectId, conversationId, turnsByRoute);
        return jdbc.query(
                """
                SELECT id, parent_stage_id, stage_order, title, status, created_at
                FROM contextflow.main_stages
                WHERE project_id = ? AND conversation_id = ? AND status <> 'DELETING'
                ORDER BY stage_order
                """,
                (rs, index) -> {
                    UUID stageId = uuid(rs, "id");
                    return StageExport.builder()
                            .id(stageId)
                            .parentStageId(uuid(rs, "parent_stage_id"))
                            .stageOrder(rs.getInt("stage_order"))
                            .title(rs.getString("title"))
                            .status(rs.getString("status"))
                            .createdAt(instant(rs, "created_at"))
                            .chapters(chaptersByStage.getOrDefault(stageId, List.of()))
                            .turns(turnsByRoute.getOrDefault(stageId, List.of()))
                            .subBranches(branchesByStage.getOrDefault(stageId, List.of()))
                            .build();
                },
                projectId,
                conversationId);
    }

    private Map<UUID, List<ChapterExport>> findChaptersByStage(
            UUID projectId, UUID conversationId) {
        return groupBy(
                """
                SELECT ch.main_stage_id AS parent_id, ch.id, ch.title, ch.display_order,
                       ch.start_sequence_no, ch.end_sequence_no, cs.summary_text
                FROM contextflow.chapters ch
                LEFT JOIN contextflow.chapter_summaries cs
                  ON cs.project_id = ch.project_id
                 AND cs.chapter_id = ch.id
                 AND cs.source_revision_snapshot = ch.source_revision
                 AND cs.approval_status IN ('USER_APPROVED', 'USER_EDITED')
                WHERE ch.project_id = ? AND ch.conversation_id = ?
                ORDER BY ch.display_order, ch.id
                """,
                (rs, index) ->
                        ChapterExport.builder()
                                .id(uuid(rs, "id"))
                                .title(rs.getString("title"))
                                .displayOrder(rs.getInt("display_order"))
                                .startSequenceNo(rs.getObject("start_sequence_no", Long.class))
                                .endSequenceNo(rs.getObject("end_sequence_no", Long.class))
                                .approvedSummary(rs.getString("summary_text"))
                                .build(),
                projectId,
                conversationId);
    }

    private Map<UUID, List<SubBranchExport>> findSubBranchesByStage(
            UUID projectId, UUID conversationId, Map<UUID, List<TurnExport>> turnsByRoute) {
        return groupBy(
                """
                SELECT main_stage_id AS parent_id, id, anchor_turn_id, title, status
                FROM contextflow.sub_branches
                WHERE project_id = ? AND conversation_id = ? AND status <> 'DELETING'
                ORDER BY created_at, id
                """,
                (rs, index) -> {
                    UUID branchId = uuid(rs, "id");
                    return SubBranchExport.builder()
                            .id(branchId)
                            .anchorTurnId(uuid(rs, "anchor_turn_id"))
                            .title(rs.getString("title"))
                            .status(rs.getString("status"))
                            .turns(turnsByRoute.getOrDefault(branchId, List.of()))
                            .build();
                },
                projectId,
                conversationId);
    }

    /** Turns keyed by their route: the Sub-Branch they belong to, otherwise the Main Stage. */
    private Map<UUID, List<TurnExport>> findTurnsByRoute(
            UUID projectId, UUID conversationId, Map<UUID, TombstoneExport> tombstones) {
        Map<UUID, List<QuoteExport>> quotesByTurn =
                findQuotesByTurn(projectId, conversationId, tombstones);
        Map<UUID, List<MainReferenceExport>> referencesByTurn =
                findMainReferencesByTurn(projectId, conversationId);
        return groupBy(
                """
                SELECT coalesce(sub_branch_id, main_stage_id) AS parent_id, id, chapter_id,
                       sequence_no, user_content_blocks::text AS user_content_blocks,
                       assistant_text, created_at
                FROM contextflow.turns
                WHERE project_id = ? AND conversation_id = ?
                ORDER BY sequence_no
                """,
                (rs, index) -> {
                    UUID turnId = uuid(rs, "id");
                    return TurnExport.builder()
                            .id(turnId)
                            .chapterId(uuid(rs, "chapter_id"))
                            .sequenceNo(rs.getLong("sequence_no"))
                            .userContentBlocks(
                                    payloadConverter.toContentBlocks(
                                            rs.getString("user_content_blocks")))
                            .quotes(quotesByTurn.getOrDefault(turnId, List.of()))
                            .mainReferences(referencesByTurn.getOrDefault(turnId, List.of()))
                            .assistantText(rs.getString("assistant_text"))
                            .createdAt(instant(rs, "created_at"))
                            .build();
                },
                projectId,
                conversationId);
    }

    private Map<UUID, List<QuoteExport>> findQuotesByTurn(
            UUID projectId, UUID conversationId, Map<UUID, TombstoneExport> tombstones) {
        return groupBy(
                """
                SELECT turn_id AS parent_id, id, source_kind, snapshot_text, link_status,
                       tombstone_id
                FROM contextflow.turn_quote_references
                WHERE project_id = ? AND conversation_id = ?
                ORDER BY created_at, id
                """,
                (rs, index) ->
                        new QuoteExport(
                                uuid(rs, "id"),
                                rs.getString("source_kind"),
                                rs.getString("snapshot_text"),
                                rs.getString("link_status"),
                                tombstones.get(uuid(rs, "tombstone_id"))),
                projectId,
                conversationId);
    }

    private Map<UUID, List<MainReferenceExport>> findMainReferencesByTurn(
            UUID projectId, UUID conversationId) {
        return groupBy(
                """
                SELECT turn_id AS parent_id, granularity, display_label, link_status
                FROM contextflow.turn_main_references
                WHERE project_id = ? AND conversation_id = ?
                ORDER BY created_at, id
                """,
                (rs, index) ->
                        new MainReferenceExport(
                                rs.getString("granularity"),
                                rs.getString("display_label"),
                                rs.getString("link_status")),
                projectId,
                conversationId);
    }

    /** Groups rows by their {@code parent_id} column, keeping the query order. */
    private <T> Map<UUID, List<T>> groupBy(String sql, RowMapper<T> mapper, Object... args) {
        Map<UUID, List<T>> grouped = new HashMap<>();
        jdbc.query(
                sql,
                rs -> {
                    grouped.computeIfAbsent(uuid(rs, "parent_id"), key -> new ArrayList<>())
                            .add(mapper.mapRow(rs, rs.getRow()));
                },
                args);
        return grouped;
    }

    private static UUID uuid(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, UUID.class);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        return rs.getTimestamp(column).toInstant();
    }
}
