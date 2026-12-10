package com.contextflow.ai.repository;

import com.contextflow.context.repository.WorkspaceLookupRepository;
import com.contextflow.conversation.dto.QuoteSourceKind;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ChatPrecheckRepository {
    private static final String MAIN_REFERENCE_TURNS_SQL =
            """
            SELECT concat_ws(E'\\n', concat('User: ', (
                SELECT string_agg(CASE b.block->>'type'
                    WHEN 'TEXT' THEN b.block->>'text'
                    WHEN 'QUOTE_REF' THEN q.snapshot_text
                END, E'\\n' ORDER BY b.position)
                FROM jsonb_array_elements(t.user_content_blocks)
                    WITH ORDINALITY AS b(block, position)
                LEFT JOIN contextflow.turn_quote_references q
                    ON q.project_id = t.project_id AND q.turn_id = t.id
                    AND q.id::text = coalesce(b.block->>'quoteRefId', b.block->>'quote_ref_id')
            )), concat('Assistant: ', t.assistant_text)) AS turn_text
            FROM contextflow.turns t
            WHERE t.project_id = ? AND t.conversation_id = ? AND t.main_stage_id = ?
              AND t.sub_branch_id IS NULL
            """;

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    /** Count the latest eight active turns, including opaque signatures and quote snapshots. */
    public long continuityBytes(UUID projectId, UUID epochId) {
        return jdbcTemplate.queryForObject(
                """
                SELECT COALESCE(SUM(octet_length(e.native_output_steps::text)::bigint
                    + COALESCE((SELECT sum(octet_length(b->>'text')) FROM jsonb_array_elements(t.user_content_blocks) b WHERE b->>'type'='TEXT'),0)
                    + COALESCE((SELECT sum(octet_length(q.snapshot_text)) FROM contextflow.turn_quote_references q WHERE q.turn_id=t.id),0)
                ),0)::bigint
                FROM (
                  SELECT e.*, row_number() OVER (ORDER BY e.ordinal DESC) AS active_position
                  FROM contextflow.continuity_turn_entries e
                  WHERE e.project_id=? AND e.epoch_id=?
                ) e JOIN contextflow.turns t
                  ON t.project_id=e.project_id AND t.id=e.turn_id
                WHERE e.active_position <= 8
                """,
                Long.class,
                projectId,
                epochId);
    }

    /** Held through request acceptance, so lifecycle mutations see all accepted chats. */
    public boolean lockConversationForChat(UUID projectId, UUID conversationId) {
        return !jdbcTemplate
                .queryForList(
                        """
                        SELECT id FROM contextflow.conversations
                        WHERE project_id = ? AND id = ? FOR SHARE
                        """,
                        UUID.class,
                        projectId,
                        conversationId)
                .isEmpty();
    }

    public Optional<Long> findEffectiveUserMonthlyLimit(UUID userId) {
        Optional<Long> userOverride = queryLimit("USER", userId);
        if (userOverride.isPresent()) {
            return userOverride;
        }
        return queryLimit("GLOBAL_DEFAULT", null);
    }

    public Optional<Long> findProjectMonthlyLimit(UUID projectId) {
        return queryLimit("PROJECT", projectId);
    }

    public long findUserMonthlyTokens(UUID userId, String periodKey) {
        List<Long> rows =
                jdbcTemplate.query(
                        """
                        SELECT total_input_tokens + total_output_tokens AS used
                        FROM contextflow.user_usage_counters
                        WHERE user_id = ? AND period_key = ?
                        """,
                        (rs, idx) -> rs.getLong("used"),
                        userId,
                        periodKey);
        return rows.isEmpty() ? 0L : rows.getFirst();
    }

    public long findProjectMonthlyTokens(UUID projectId, Instant monthStartUtc) {
        Long used =
                jdbcTemplate.queryForObject(
                        """
                        SELECT COALESCE(SUM(accounted_input_tokens + accounted_output_tokens), 0)
                        FROM contextflow.ai_usage_records
                        WHERE contextflow_project_id = ?
                          AND occurred_at >= ?
                        """,
                        Long.class,
                        projectId,
                        Timestamp.from(monthStartUtc));
        return used == null ? 0L : used;
    }

    public double findExplicitRefCapRatio(double defaultRatio) {
        List<String> rows =
                jdbcTemplate.query(
                        """
                        SELECT setting_value::text AS value_text
                        FROM contextflow.platform_settings
                        WHERE setting_key = 'explicit_ref_cap_ratio'
                        """,
                        (rs, idx) -> rs.getString("value_text"));
        if (rows.isEmpty() || rows.getFirst() == null) {
            return defaultRatio;
        }
        try {
            JsonNode node = objectMapper.readTree(rows.getFirst());
            double val =
                    node.isNumber()
                            ? node.asDouble()
                            : (node.hasNonNull("value") ? node.get("value").asDouble(-1d) : -1d);
            return (val > 0d && val <= 1d) ? val : defaultRatio;
        } catch (JsonProcessingException ignored) {
            return defaultRatio;
        }
    }

    public Optional<QuoteSourceData> findQuoteSource(
            UUID projectId, QuoteSourceKind kind, UUID sourceId) {
        return switch (kind) {
            case MAIN_TURN -> findTurnQuoteSource(projectId, sourceId, false);
            case SUB_BRANCH_TURN -> findTurnQuoteSource(projectId, sourceId, true);
            case KB_ITEM ->
                    jdbcTemplate
                            .query(
                                    """
                                    SELECT content, source_revision::text AS rev
                                    FROM contextflow.knowledge_items
                                    WHERE project_id = ? AND id = ? AND is_active = true
                                    """,
                                    (rs, idx) ->
                                            QuoteSourceData.builder()
                                                    .text(rs.getString("content"))
                                                    .sourceRevision(rs.getString("rev"))
                                                    .excludeFromAutoKb(false)
                                                    .build(),
                                    projectId,
                                    sourceId)
                            .stream()
                            .findFirst();
            case SOT_RECORD ->
                    jdbcTemplate
                            .query(
                                    """
                                    SELECT decision_content, source_revision::text AS rev
                                    FROM contextflow.sot_decisions
                                    WHERE project_id = ? AND id = ? AND status IN ('ACTIVE', 'SUPERSEDED')
                                    """,
                                    (rs, idx) ->
                                            QuoteSourceData.builder()
                                                    .text(rs.getString("decision_content"))
                                                    .sourceRevision(rs.getString("rev"))
                                                    .excludeFromAutoKb(false)
                                                    .build(),
                                    projectId,
                                    sourceId)
                            .stream()
                            .findFirst();
            case CHAPTER_SUMMARY ->
                    jdbcTemplate
                            .query(
                                    """
                                    SELECT cs.summary_text, cs.version::text AS rev FROM contextflow.chapter_summaries cs
                                    JOIN contextflow.chapters ch ON ch.id=cs.chapter_id AND ch.source_revision=cs.source_revision_snapshot
                                    JOIN contextflow.main_stages ms ON ms.id=ch.main_stage_id
                                    JOIN contextflow.conversations c ON c.id=ch.conversation_id
                                    WHERE cs.project_id = ? AND cs.id = ?
                                      AND cs.approval_status IN ('USER_APPROVED', 'USER_EDITED')
                                      AND ms.status IN ('ACTIVE','LOCKED_READONLY') AND c.status<>'DELETING'
                                    """,
                                    (rs, idx) ->
                                            QuoteSourceData.builder()
                                                    .text(rs.getString("summary_text"))
                                                    .sourceRevision(rs.getString("rev"))
                                                    .excludeFromAutoKb(false)
                                                    .build(),
                                    projectId,
                                    sourceId)
                            .stream()
                            .findFirst();
        };
    }

    public Optional<MainRefSourceData> findMainStageRef(
            UUID projectId, UUID conversationId, UUID stageId) {
        List<String> titles =
                jdbcTemplate.query(
                        """
                        SELECT title
                        FROM contextflow.main_stages
                        WHERE project_id = ? AND conversation_id = ? AND id = ?
                          AND status IN ('ACTIVE', 'LOCKED_READONLY')
                        """,
                        (rs, idx) -> rs.getString("title"),
                        projectId,
                        conversationId,
                        stageId);
        if (titles.isEmpty()) {
            return Optional.empty();
        }
        String turnsText =
                String.join(
                        "\n",
                        jdbcTemplate.query(
                                MAIN_REFERENCE_TURNS_SQL + "ORDER BY t.sequence_no ASC",
                                (rs, idx) -> rs.getString("turn_text"),
                                projectId,
                                conversationId,
                                stageId));
        return Optional.of(
                MainRefSourceData.builder()
                        .displayLabel(titles.getFirst())
                        .snapshotText(turnsText.isBlank() ? titles.getFirst() : turnsText)
                        .sourceRevision("1")
                        .build());
    }

    public Optional<MainRefSourceData> findChapterRef(
            UUID projectId, UUID conversationId, UUID stageId, UUID chapterId) {
        List<MainRefSourceData> chapters =
                jdbcTemplate.query(
                        """
                        SELECT ch.title, ch.source_revision::text AS rev
                        FROM contextflow.chapters ch
                        JOIN contextflow.main_stages ms
                          ON ms.project_id = ch.project_id
                         AND ms.conversation_id = ch.conversation_id
                         AND ms.id = ch.main_stage_id
                        WHERE ch.project_id = ? AND ch.conversation_id = ?
                          AND ch.main_stage_id = ? AND ch.id = ?
                          AND ms.status IN ('ACTIVE', 'LOCKED_READONLY')
                        """,
                        (rs, idx) ->
                                MainRefSourceData.builder()
                                        .displayLabel(rs.getString("title"))
                                        .sourceRevision(rs.getString("rev"))
                                        .build(),
                        projectId,
                        conversationId,
                        stageId,
                        chapterId);
        if (chapters.isEmpty()) {
            return Optional.empty();
        }
        MainRefSourceData data = chapters.getFirst();
        String turnsText =
                String.join(
                        "\n",
                        jdbcTemplate.query(
                                MAIN_REFERENCE_TURNS_SQL
                                        + "AND t.chapter_id = ? ORDER BY t.sequence_no ASC",
                                (rs, idx) -> rs.getString("turn_text"),
                                projectId,
                                conversationId,
                                stageId,
                                chapterId));
        data.setSnapshotText(turnsText.isBlank() ? data.getDisplayLabel() : turnsText);
        return Optional.of(data);
    }

    public Optional<MainRefSourceData> findMainTurnRef(
            UUID projectId, UUID conversationId, UUID stageId, UUID turnId) {
        List<MainRefSourceData> rows =
                jdbcTemplate.query(
                        """
                        SELECT t.sequence_no, t.source_revision::text AS rev,
                               (SELECT string_agg(CASE b.block->>'type'
                                    WHEN 'TEXT' THEN b.block->>'text'
                                    WHEN 'QUOTE_REF' THEN q.snapshot_text END, E'\\n' ORDER BY b.position)
                                  FROM jsonb_array_elements(t.user_content_blocks)
                                    WITH ORDINALITY AS b(block, position)
                                  LEFT JOIN contextflow.turn_quote_references q
                                    ON q.project_id=t.project_id AND q.turn_id=t.id
                                   AND q.id::text=coalesce(b.block->>'quoteRefId',b.block->>'quote_ref_id')) AS user_text,
                               t.assistant_text
                        FROM contextflow.turns t
                        JOIN contextflow.main_stages ms
                          ON ms.project_id = t.project_id
                         AND ms.conversation_id = t.conversation_id
                         AND ms.id = t.main_stage_id
                        WHERE t.project_id = ? AND t.conversation_id = ?
                          AND t.main_stage_id = ? AND t.id = ?
                          AND t.sub_branch_id IS NULL
                          AND ms.status IN ('ACTIVE', 'LOCKED_READONLY')
                          AND NOT EXISTS (
                              SELECT 1 FROM contextflow.tombstones tb
                              WHERE tb.project_id = t.project_id
                                AND tb.object_type = 'TURN'
                                AND tb.original_object_id = t.id
                          )
                        """,
                        (rs, idx) ->
                                MainRefSourceData.builder()
                                        .displayLabel("Turn #" + rs.getLong("sequence_no"))
                                        .sourceRevision(rs.getString("rev"))
                                        .snapshotText(
                                                "User: "
                                                        + java.util.Objects.toString(
                                                                rs.getString("user_text"), "")
                                                        + "\nAssistant: "
                                                        + java.util.Objects.toString(
                                                                rs.getString("assistant_text"), ""))
                                        .build(),
                        projectId,
                        conversationId,
                        stageId,
                        turnId);
        return rows.stream().findFirst();
    }

    private Optional<QuoteSourceData> findTurnQuoteSource(
            UUID projectId, UUID turnId, boolean subBranch) {
        String branchClause =
                subBranch
                        ? """
                        AND t.sub_branch_id IS NOT NULL
                        AND EXISTS (
                            SELECT 1 FROM contextflow.sub_branches sb
                            WHERE sb.project_id = t.project_id
                              AND sb.id = t.sub_branch_id
                              AND sb.status <> 'DELETING'
                        )
                        """
                        : "AND t.sub_branch_id IS NULL";
        List<QuoteSourceData> rows =
                jdbcTemplate.query(
                        """
                        SELECT t.user_content_blocks::text AS user_blocks_json,
                               t.assistant_text,
                               t.source_revision::text AS rev
                        FROM contextflow.turns t
                        JOIN contextflow.conversations c ON c.id=t.conversation_id
                        JOIN contextflow.main_stages ms ON ms.id=t.main_stage_id
                        WHERE t.project_id = ? AND t.id = ? AND c.status<>'DELETING'
                          AND ms.status IN ('ACTIVE','LOCKED_READONLY')
                        """
                                + branchClause
                                + """
                                  AND NOT EXISTS (
                                      SELECT 1 FROM contextflow.tombstones tb
                                      WHERE tb.project_id = t.project_id
                                        AND tb.object_type = 'TURN'
                                        AND tb.original_object_id = t.id
                                  )
                                """,
                        (rs, idx) ->
                                QuoteSourceData.builder()
                                        .text(
                                                WorkspaceLookupRepository.formatTurnCanonical(
                                                        objectMapper,
                                                        rs.getString("user_blocks_json"),
                                                        rs.getString("assistant_text")))
                                        .sourceRevision(rs.getString("rev"))
                                        .excludeFromAutoKb(subBranch)
                                        .build(),
                        projectId,
                        turnId);
        return rows.stream().findFirst();
    }

    private Optional<Long> queryLimit(String scopeType, UUID scopeId) {
        List<Long> rows =
                scopeId == null
                        ? jdbcTemplate.query(
                                """
                                SELECT max_monthly_tokens
                                FROM contextflow.usage_quota_limits
                                WHERE scope_type = ? AND scope_id IS NULL
                                """,
                                (rs, idx) -> rs.getObject("max_monthly_tokens", Long.class),
                                scopeType)
                        : jdbcTemplate.query(
                                """
                                SELECT max_monthly_tokens
                                FROM contextflow.usage_quota_limits
                                WHERE scope_type = ? AND scope_id = ?
                                """,
                                (rs, idx) -> rs.getObject("max_monthly_tokens", Long.class),
                                scopeType,
                                scopeId);
        return rows.stream().filter(val -> val != null).findFirst();
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuoteSourceData {
        private String text;
        private String sourceRevision;
        private boolean excludeFromAutoKb;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MainRefSourceData {
        private String displayLabel;
        private String sourceRevision;
        private String snapshotText;
    }
}
