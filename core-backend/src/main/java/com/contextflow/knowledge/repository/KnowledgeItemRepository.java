package com.contextflow.knowledge.repository;

import com.contextflow.knowledge.dto.KnowledgeEmbeddingSummary;
import com.contextflow.knowledge.dto.KnowledgeItemResponse;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class KnowledgeItemRepository {
    private static final String BASE_SELECT =
            """
            SELECT ki.id,
                   ki.project_id,
                   ki.item_type,
                   ki.source_conversation_id,
                   ki.source_stage_id,
                   ki.source_turn_id,
                   ki.source_branch_id,
                   ki.promoted_from_quote_ref_id,
                   COALESCE(ki.source_tombstone_id, qr.tombstone_id) AS effective_tombstone_id,
                   COALESCE(t.display_label, qrt.display_label) AS effective_tombstone_label,
                   CASE
                       WHEN ki.source_tombstone_id IS NOT NULL OR qr.link_status = 'UNAVAILABLE'
                           THEN 'UNAVAILABLE'
                       ELSE 'AVAILABLE'
                   END AS source_link_status,
                   ki.source_revision,
                   ki.title,
                   ki.content,
                   ki.created_at,
                   ki.updated_at
            FROM contextflow.knowledge_items ki
            LEFT JOIN contextflow.tombstones t
              ON t.project_id = ki.project_id AND t.id = ki.source_tombstone_id
            LEFT JOIN contextflow.turn_quote_references qr
              ON qr.project_id = ki.project_id AND qr.id = ki.promoted_from_quote_ref_id
            LEFT JOIN contextflow.tombstones qrt
              ON qrt.project_id = ki.project_id AND qrt.id = qr.tombstone_id
            WHERE ki.project_id = ?
              AND ki.is_active = true
              AND ki.soft_deleted_at IS NULL
            """;

    private final JdbcTemplate jdbcTemplate;

    public List<KnowledgeItemResponse> listActive(UUID projectId, String itemType, String query) {
        StringBuilder sql = new StringBuilder(BASE_SELECT);
        List<Object> params = new ArrayList<>();
        params.add(projectId);

        if (itemType != null && !itemType.isBlank()) {
            sql.append(" AND ki.item_type = ? ");
            params.add(itemType);
        }
        if (query != null && !query.isBlank()) {
            String trimmed = query.trim();
            String likePattern = "%" + escapeLike(trimmed) + "%";
            sql.append(
                    """
                     AND (
                         ki.title ILIKE ? ESCAPE '\\'
                         OR ki.content ILIKE ? ESCAPE '\\'
                         OR EXISTS (
                             SELECT 1
                             FROM contextflow.knowledge_chunks kc
                             WHERE kc.project_id = ki.project_id
                               AND kc.knowledge_item_id = ki.id
                               AND kc.is_active = true
                               AND kc.search_document @@ websearch_to_tsquery('public.cf_vi'::regconfig, ?)
                         )
                     )
                    """);
            params.add(likePattern);
            params.add(likePattern);
            params.add(trimmed);
        }

        sql.append(" ORDER BY ki.created_at DESC, ki.id ASC ");
        return jdbcTemplate.query(sql.toString(), this::mapRow, params.toArray());
    }

    public Optional<KnowledgeItemResponse> findActiveById(UUID projectId, UUID itemId) {
        List<KnowledgeItemResponse> rows =
                jdbcTemplate.query(
                        BASE_SELECT + " AND ki.id = ? LIMIT 1 ", this::mapRow, projectId, itemId);
        return rows.stream().findFirst();
    }

    public KnowledgeEmbeddingSummary loadEmbeddingSummary(
            UUID projectId, UUID itemId, long sourceRevision) {
        List<UUID> activeGenIds =
                jdbcTemplate.query(
                        """
                        SELECT id
                        FROM contextflow.index_generations
                        WHERE project_id = ? AND status = 'ACTIVE'
                        LIMIT 1
                        """,
                        (rs, rowNum) -> rs.getObject("id", UUID.class),
                        projectId);
        if (activeGenIds.isEmpty()) {
            return new KnowledgeEmbeddingSummary("NOT_INDEXED", 0, 0, 0, 0, null);
        }
        UUID activeGenId = activeGenIds.getFirst();

        ChunkCounts counts =
                jdbcTemplate.queryForObject(
                        """
                        SELECT count(*)::int AS total_chunks,
                               count(*) FILTER (WHERE embedding IS NOT NULL)::int AS embedded_chunks
                        FROM contextflow.knowledge_chunks
                        WHERE project_id = ?
                          AND knowledge_item_id = ?
                          AND index_generation_id = ?
                          AND is_active = true
                        """,
                        (rs, rowNum) ->
                                new ChunkCounts(
                                        rs.getInt("total_chunks"), rs.getInt("embedded_chunks")),
                        projectId,
                        itemId,
                        activeGenId);
        int totalChunks = counts != null ? counts.total() : 0;
        int embeddedChunks = counts != null ? counts.embedded() : 0;

        OutboxCounts outbox =
                jdbcTemplate.queryForObject(
                        """
                        SELECT count(*) FILTER (WHERE status = 'PENDING')::int AS pending_cnt,
                               count(*) FILTER (WHERE status = 'IN_PROGRESS')::int AS in_progress_cnt,
                               count(*) FILTER (WHERE status = 'CONFIGURATION_BLOCKED')::int AS config_blocked_cnt,
                               count(*) FILTER (WHERE status = 'HARD_QUOTA_BLOCKED')::int AS quota_blocked_cnt,
                               count(*) FILTER (WHERE status = 'FAILED')::int AS failed_cnt,
                               max(last_error_code) FILTER (
                                   WHERE status IN ('CONFIGURATION_BLOCKED', 'HARD_QUOTA_BLOCKED', 'FAILED')
                               ) AS last_error_code
                        FROM contextflow.embedding_outbox
                        WHERE project_id = ?
                          AND knowledge_item_id = ?
                          AND index_generation_id = ?
                          AND source_revision = ?
                        """,
                        (rs, rowNum) ->
                                new OutboxCounts(
                                        rs.getInt("pending_cnt"),
                                        rs.getInt("in_progress_cnt"),
                                        rs.getInt("config_blocked_cnt"),
                                        rs.getInt("quota_blocked_cnt"),
                                        rs.getInt("failed_cnt"),
                                        rs.getString("last_error_code")),
                        projectId,
                        itemId,
                        activeGenId,
                        sourceRevision);

        int pending = outbox != null ? outbox.pending() : 0;
        int inProgress = outbox != null ? outbox.inProgress() : 0;
        int configBlocked = outbox != null ? outbox.configBlocked() : 0;
        int quotaBlocked = outbox != null ? outbox.quotaBlocked() : 0;
        int failed = outbox != null ? outbox.failed() : 0;
        int failedOrBlocked = configBlocked + quotaBlocked + failed;
        String lastErrorCode = outbox != null ? outbox.lastErrorCode() : null;

        String status =
                deriveEmbeddingStatus(
                        totalChunks,
                        embeddedChunks,
                        pending,
                        inProgress,
                        configBlocked,
                        quotaBlocked,
                        failed);
        return new KnowledgeEmbeddingSummary(
                status, totalChunks, embeddedChunks, pending, failedOrBlocked, lastErrorCode);
    }

    public static String deriveEmbeddingStatus(
            int totalChunks,
            int embeddedChunks,
            int pending,
            int inProgress,
            int configBlocked,
            int quotaBlocked,
            int failed) {
        if (totalChunks == 0) {
            return "NOT_INDEXED";
        }
        if (embeddedChunks >= totalChunks) {
            return "INDEXED";
        }
        if (configBlocked > 0) {
            return "CONFIGURATION_BLOCKED";
        }
        if (quotaBlocked > 0) {
            return "HARD_QUOTA_BLOCKED";
        }
        if (failed > 0) {
            return "FAILED";
        }
        if (inProgress > 0) {
            return "IN_PROGRESS";
        }
        if (pending > 0) {
            return "PENDING";
        }
        return "PARTIAL";
    }

    public Optional<UUID> lockActiveForDelete(UUID projectId, UUID itemId) {
        List<UUID> ids =
                jdbcTemplate.query(
                        """
                        SELECT id
                        FROM contextflow.knowledge_items
                        WHERE project_id = ?
                          AND id = ?
                          AND is_active = true
                          AND soft_deleted_at IS NULL
                        FOR UPDATE
                        """,
                        (rs, rowNum) -> rs.getObject("id", UUID.class),
                        projectId,
                        itemId);
        return ids.stream().findFirst();
    }

    public int cancelOpenOutboxForItem(UUID projectId, UUID itemId) {
        return jdbcTemplate.update(
                """
                UPDATE contextflow.embedding_outbox
                SET status = 'CANCELLED',
                    worker_token = NULL,
                    lease_expires_at = NULL,
                    error_category = 'SOURCE_INVALIDATED',
                    last_error_code = 'KNOWLEDGE_ITEM_DELETED',
                    updated_at = now()
                WHERE project_id = ?
                  AND knowledge_item_id = ?
                  AND status IN ('PENDING', 'IN_PROGRESS', 'CONFIGURATION_BLOCKED', 'HARD_QUOTA_BLOCKED')
                """,
                projectId,
                itemId);
    }

    public int deactivateAllChunksForItem(UUID projectId, UUID itemId) {
        return jdbcTemplate.update(
                """
                UPDATE contextflow.knowledge_chunks
                SET is_active = false
                WHERE project_id = ?
                  AND knowledge_item_id = ?
                  AND is_active = true
                """,
                projectId,
                itemId);
    }

    public int softDeleteItem(UUID projectId, UUID itemId) {
        return jdbcTemplate.update(
                """
                UPDATE contextflow.knowledge_items
                SET is_active = false,
                    soft_deleted_at = now(),
                    updated_at = now()
                WHERE project_id = ?
                  AND id = ?
                  AND is_active = true
                """,
                projectId,
                itemId);
    }

    public Optional<QuoteReferenceRow> findQuoteReference(UUID projectId, UUID quoteRefId) {
        List<QuoteReferenceRow> rows =
                jdbcTemplate.query(
                        """
                        SELECT id, project_id, conversation_id, turn_id, source_kind, source_id,
                               snapshot_text, link_status, tombstone_id
                        FROM contextflow.turn_quote_references
                        WHERE project_id = ? AND id = ?
                        LIMIT 1
                        """,
                        (rs, rowNum) ->
                                new QuoteReferenceRow(
                                        rs.getObject("id", UUID.class),
                                        rs.getObject("project_id", UUID.class),
                                        rs.getObject("conversation_id", UUID.class),
                                        rs.getObject("turn_id", UUID.class),
                                        rs.getString("source_kind"),
                                        rs.getObject("source_id", UUID.class),
                                        rs.getString("snapshot_text"),
                                        rs.getString("link_status"),
                                        rs.getObject("tombstone_id", UUID.class)),
                        projectId,
                        quoteRefId);
        return rows.stream().findFirst();
    }

    public Optional<UUID> findActivePromotedQuoteId(UUID projectId, UUID quoteRefId) {
        List<UUID> ids =
                jdbcTemplate.query(
                        """
                        SELECT id
                        FROM contextflow.knowledge_items
                        WHERE project_id = ?
                          AND promoted_from_quote_ref_id = ?
                          AND is_active = true
                        LIMIT 1
                        """,
                        (rs, rowNum) -> rs.getObject("id", UUID.class),
                        projectId,
                        quoteRefId);
        return ids.stream().findFirst();
    }

    public Optional<UUID> insertPromotedQuoteIfAbsent(
            UUID projectId,
            UUID conversationId,
            UUID turnId,
            UUID quoteRefId,
            UUID sourceTombstoneId,
            String title,
            String content) {
        UUID candidateId = UUID.randomUUID();
        List<UUID> ids =
                jdbcTemplate.query(
                        """
                        INSERT INTO contextflow.knowledge_items (
                            id, project_id, item_type, source_conversation_id, source_stage_id,
                            source_turn_id, source_branch_id, promoted_from_quote_ref_id,
                            source_tombstone_id, source_revision, title, content, is_active
                        )
                        VALUES (?, ?, 'PROMOTED_QUOTE', ?, NULL, ?, NULL, ?, ?, 1, ?, ?, true)
                        ON CONFLICT (project_id, promoted_from_quote_ref_id)
                            WHERE promoted_from_quote_ref_id IS NOT NULL AND is_active = true
                        DO NOTHING
                        RETURNING id
                        """,
                        (rs, rowNum) -> rs.getObject("id", UUID.class),
                        candidateId,
                        projectId,
                        conversationId,
                        turnId,
                        quoteRefId,
                        sourceTombstoneId,
                        title,
                        content);
        return ids.stream().findFirst();
    }

    private KnowledgeItemResponse mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new KnowledgeItemResponse(
                rs.getObject("id", UUID.class),
                rs.getObject("project_id", UUID.class),
                rs.getString("item_type"),
                rs.getObject("source_conversation_id", UUID.class),
                rs.getObject("source_stage_id", UUID.class),
                rs.getObject("source_turn_id", UUID.class),
                rs.getObject("source_branch_id", UUID.class),
                rs.getObject("promoted_from_quote_ref_id", UUID.class),
                rs.getObject("effective_tombstone_id", UUID.class),
                rs.getString("effective_tombstone_label"),
                rs.getString("source_link_status"),
                rs.getLong("source_revision"),
                rs.getString("title"),
                rs.getString("content"),
                toInstant(rs.getTimestamp("created_at")),
                toInstant(rs.getTimestamp("updated_at")));
    }

    private static java.time.Instant toInstant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }

    private static String escapeLike(String input) {
        return input.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private record ChunkCounts(int total, int embedded) {}

    private record OutboxCounts(
            int pending,
            int inProgress,
            int configBlocked,
            int quotaBlocked,
            int failed,
            String lastErrorCode) {}

    public record QuoteReferenceRow(
            UUID id,
            UUID projectId,
            UUID conversationId,
            UUID turnId,
            String sourceKind,
            UUID sourceId,
            String snapshotText,
            String linkStatus,
            UUID tombstoneId) {}
}
