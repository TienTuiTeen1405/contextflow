package com.contextflow.context.repository;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.context.dto.DualPaneSourceResponse;
import com.contextflow.context.dto.MainReferenceCandidatesResponse;
import com.contextflow.context.dto.MainReferenceChapterCandidateResponse;
import com.contextflow.context.dto.MainReferenceStageCandidateResponse;
import com.contextflow.context.dto.MainReferenceTurnCandidateResponse;
import com.contextflow.context.dto.ProjectSearchHitResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class WorkspaceLookupRepository {
    private static final int SNIPPET_MAX_CHARS = 200;

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public List<ProjectSearchHitResponse> searchWorkspace(
            UUID projectId, String query, Set<String> types, int limit) {
        String trimmed = query.trim();
        String like = "%" + escapeLike(trimmed) + "%";
        List<ProjectSearchHitResponse> hits = new ArrayList<>();

        if (types.contains("TURN")) {
            hits.addAll(searchTurns(projectId, like, limit));
        }
        if (types.contains("KB_ITEM")) {
            hits.addAll(searchKnowledgeItems(projectId, trimmed, like, limit));
        }
        if (types.contains("SOT_RECORD")) {
            hits.addAll(searchSotDecisions(projectId, like, limit));
        }
        if (types.contains("CHAPTER")) {
            hits.addAll(searchChapters(projectId, like, limit));
        }

        hits.sort(
                Comparator.comparing(
                                ProjectSearchHitResponse::updatedAt,
                                Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(ProjectSearchHitResponse::id));
        return hits.size() > limit ? hits.subList(0, limit) : hits;
    }

    private List<ProjectSearchHitResponse> searchTurns(UUID projectId, String like, int limit) {
        return jdbcTemplate.query(
                """
                SELECT t.id,
                       t.conversation_id,
                       t.main_stage_id,
                       t.sub_branch_id,
                       t.user_content_blocks::text AS user_blocks_json,
                       t.assistant_text,
                       t.source_revision,
                       t.created_at
                FROM contextflow.turns t
                JOIN contextflow.conversations c
                  ON c.project_id = t.project_id AND c.id = t.conversation_id
                JOIN contextflow.main_stages ms
                  ON ms.project_id = t.project_id AND ms.conversation_id = t.conversation_id
                 AND ms.id = t.main_stage_id
                LEFT JOIN contextflow.sub_branches sb
                  ON sb.project_id = t.project_id AND sb.conversation_id = t.conversation_id
                 AND sb.main_stage_id = t.main_stage_id AND sb.id = t.sub_branch_id
                WHERE t.project_id = ?
                  AND c.status <> 'DELETING'
                  AND ms.status NOT IN ('DELETING', 'DELETION_PREPARING')
                  AND (t.sub_branch_id IS NULL OR sb.status <> 'DELETING')
                  AND (
                      t.user_content_blocks::text ILIKE ? ESCAPE '\\'
                      OR t.assistant_text ILIKE ? ESCAPE '\\'
                  )
                ORDER BY t.created_at DESC, t.id ASC
                LIMIT ?
                """,
                (rs, rowNum) -> {
                    UUID subBranchId = rs.getObject("sub_branch_id", UUID.class);
                    String canonical =
                            formatTurnCanonical(
                                    rs.getString("user_blocks_json"),
                                    rs.getString("assistant_text"));
                    return new ProjectSearchHitResponse(
                            "TURN",
                            subBranchId == null ? "MAIN_TURN" : "SUB_BRANCH_TURN",
                            rs.getObject("id", UUID.class),
                            rs.getObject("conversation_id", UUID.class),
                            rs.getObject("main_stage_id", UUID.class),
                            subBranchId,
                            null,
                            truncateSnippet(canonical),
                            String.valueOf(rs.getLong("source_revision")),
                            toInstant(rs.getTimestamp("created_at")));
                },
                projectId,
                like,
                like,
                limit);
    }

    private List<ProjectSearchHitResponse> searchKnowledgeItems(
            UUID projectId, String trimmedQuery, String like, int limit) {
        return jdbcTemplate.query(
                """
                SELECT ki.id,
                       ki.source_conversation_id,
                       ki.source_stage_id,
                       ki.source_branch_id,
                       ki.title,
                       ki.content,
                       ki.source_revision,
                       ki.updated_at
                FROM contextflow.knowledge_items ki
                WHERE ki.project_id = ?
                  AND ki.is_active = true
                  AND ki.soft_deleted_at IS NULL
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
                ORDER BY ki.updated_at DESC, ki.id ASC
                LIMIT ?
                """,
                (rs, rowNum) ->
                        new ProjectSearchHitResponse(
                                "KB_ITEM",
                                "KB_ITEM",
                                rs.getObject("id", UUID.class),
                                rs.getObject("source_conversation_id", UUID.class),
                                rs.getObject("source_stage_id", UUID.class),
                                rs.getObject("source_branch_id", UUID.class),
                                rs.getString("title"),
                                truncateSnippet(rs.getString("content")),
                                String.valueOf(rs.getLong("source_revision")),
                                toInstant(rs.getTimestamp("updated_at"))),
                projectId,
                like,
                like,
                trimmedQuery,
                limit);
    }

    private List<ProjectSearchHitResponse> searchSotDecisions(
            UUID projectId, String like, int limit) {
        return jdbcTemplate.query(
                """
                SELECT sd.id,
                       sd.title,
                       sd.decision_content,
                       sd.source_revision,
                       sd.updated_at
                FROM contextflow.sot_decisions sd
                WHERE sd.project_id = ?
                  AND sd.status <> 'REVOKED'
                  AND (
                      sd.title ILIKE ? ESCAPE '\\'
                      OR sd.scope_description ILIKE ? ESCAPE '\\'
                      OR sd.decision_content ILIKE ? ESCAPE '\\'
                  )
                ORDER BY sd.updated_at DESC, sd.id ASC
                LIMIT ?
                """,
                (rs, rowNum) ->
                        new ProjectSearchHitResponse(
                                "SOT_RECORD",
                                "SOT_RECORD",
                                rs.getObject("id", UUID.class),
                                null,
                                null,
                                null,
                                rs.getString("title"),
                                truncateSnippet(rs.getString("decision_content")),
                                String.valueOf(rs.getLong("source_revision")),
                                toInstant(rs.getTimestamp("updated_at"))),
                projectId,
                like,
                like,
                like,
                limit);
    }

    private List<ProjectSearchHitResponse> searchChapters(UUID projectId, String like, int limit) {
        return jdbcTemplate.query(
                """
                SELECT ch.id,
                       ch.conversation_id,
                       ch.main_stage_id,
                       ch.title,
                       ch.source_revision,
                       ch.updated_at,
                       cs.id AS summary_id,
                       cs.summary_text
                FROM contextflow.chapters ch
                JOIN contextflow.conversations c
                  ON c.project_id = ch.project_id AND c.id = ch.conversation_id
                JOIN contextflow.main_stages ms
                  ON ms.project_id = ch.project_id AND ms.conversation_id = ch.conversation_id
                 AND ms.id = ch.main_stage_id
                LEFT JOIN contextflow.chapter_summaries cs
                  ON cs.project_id = ch.project_id
                 AND cs.conversation_id = ch.conversation_id
                 AND cs.main_stage_id = ch.main_stage_id
                 AND cs.chapter_id = ch.id
                 AND cs.approval_status IN ('USER_APPROVED', 'USER_EDITED')
                WHERE ch.project_id = ?
                  AND c.status <> 'DELETING'
                  AND ms.status NOT IN ('DELETING', 'DELETION_PREPARING')
                  AND (
                      ch.title ILIKE ? ESCAPE '\\'
                      OR coalesce(cs.summary_text, '') ILIKE ? ESCAPE '\\'
                  )
                ORDER BY ch.updated_at DESC, ch.id ASC
                LIMIT ?
                """,
                (rs, rowNum) -> {
                    UUID summaryId = rs.getObject("summary_id", UUID.class);
                    String summaryText = rs.getString("summary_text");
                    String title = rs.getString("title");
                    return new ProjectSearchHitResponse(
                            "CHAPTER",
                            summaryId != null ? "CHAPTER_SUMMARY" : null,
                            rs.getObject("id", UUID.class),
                            rs.getObject("conversation_id", UUID.class),
                            rs.getObject("main_stage_id", UUID.class),
                            null,
                            title,
                            truncateSnippet(
                                    summaryText != null && !summaryText.isBlank()
                                            ? summaryText
                                            : title),
                            String.valueOf(rs.getLong("source_revision")),
                            toInstant(rs.getTimestamp("updated_at")));
                },
                projectId,
                like,
                like,
                limit);
    }

    public String formatTurnCanonical(String userBlocksJson, String assistantText) {
        return formatTurnCanonical(objectMapper, userBlocksJson, assistantText);
    }

    public static String formatTurnCanonical(
            ObjectMapper mapper, String userBlocksJson, String assistantText) {
        String userText = extractUserText(mapper, userBlocksJson);
        String assistant = assistantText == null ? "" : assistantText;
        return "User: " + userText + "\nAssistant: " + assistant;
    }

    public static String extractUserText(ObjectMapper mapper, String userBlocksJson) {
        if (userBlocksJson == null || userBlocksJson.isBlank()) {
            return "";
        }
        try {
            JsonNode arr = mapper.readTree(userBlocksJson);
            if (!arr.isArray()) {
                return "";
            }
            StringBuilder sb = new StringBuilder();
            for (JsonNode block : arr) {
                if ("TEXT".equals(block.path("type").asText())) {
                    String text = block.path("text").asText("");
                    if (!text.isEmpty()) {
                        if (!sb.isEmpty()) {
                            sb.append('\n');
                        }
                        sb.append(text);
                    }
                }
            }
            return sb.toString();
        } catch (Exception ex) {
            return "";
        }
    }

    public static String truncateSnippet(String raw) {
        if (raw == null) {
            return "";
        }
        String collapsed = raw.strip();
        if (collapsed.length() <= SNIPPET_MAX_CHARS) {
            return collapsed;
        }
        return collapsed.substring(0, SNIPPET_MAX_CHARS);
    }

    private static String escapeLike(String input) {
        return input.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static Instant toInstant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }

    public Optional<String> findConversationStatus(UUID projectId, UUID conversationId) {
        List<String> rows =
                jdbcTemplate.query(
                        """
                        SELECT status
                        FROM contextflow.conversations
                        WHERE project_id = ? AND id = ?
                        LIMIT 1
                        """,
                        (rs, rowNum) -> rs.getString("status"),
                        projectId,
                        conversationId);
        return rows.stream().findFirst();
    }

    public MainReferenceCandidatesResponse findMainReferenceCandidates(
            UUID projectId, UUID conversationId) {
        List<StageRow> stages =
                jdbcTemplate.query(
                        """
                        SELECT id, parent_stage_id, stage_order, title, status
                        FROM contextflow.main_stages
                        WHERE project_id = ?
                          AND conversation_id = ?
                          AND status IN ('ACTIVE', 'LOCKED_READONLY')
                        ORDER BY stage_order ASC, created_at ASC
                        """,
                        (rs, rowNum) ->
                                new StageRow(
                                        rs.getObject("id", UUID.class),
                                        rs.getObject("parent_stage_id", UUID.class),
                                        rs.getInt("stage_order"),
                                        rs.getString("title"),
                                        rs.getString("status")),
                        projectId,
                        conversationId);
        if (stages.isEmpty()) {
            return new MainReferenceCandidatesResponse(projectId, conversationId, List.of());
        }

        Map<UUID, List<MainReferenceChapterCandidateResponse>> chaptersByStage =
                new LinkedHashMap<>();
        jdbcTemplate.query(
                """
                SELECT ch.id, ch.main_stage_id, ch.title, ch.display_order,
                       ch.start_sequence_no, ch.end_sequence_no, ch.source_revision
                FROM contextflow.chapters ch
                JOIN contextflow.main_stages ms
                  ON ms.project_id = ch.project_id
                 AND ms.conversation_id = ch.conversation_id
                 AND ms.id = ch.main_stage_id
                WHERE ch.project_id = ?
                  AND ch.conversation_id = ?
                  AND ms.status IN ('ACTIVE', 'LOCKED_READONLY')
                ORDER BY ch.display_order ASC, ch.created_at ASC
                """,
                rs -> {
                    UUID stageId = rs.getObject("main_stage_id", UUID.class);
                    Long startSeq =
                            rs.getObject("start_sequence_no") == null
                                    ? null
                                    : rs.getLong("start_sequence_no");
                    Long endSeq =
                            rs.getObject("end_sequence_no") == null
                                    ? null
                                    : rs.getLong("end_sequence_no");
                    chaptersByStage
                            .computeIfAbsent(stageId, ignored -> new ArrayList<>())
                            .add(
                                    new MainReferenceChapterCandidateResponse(
                                            rs.getObject("id", UUID.class),
                                            stageId,
                                            rs.getString("title"),
                                            rs.getInt("display_order"),
                                            startSeq,
                                            endSeq,
                                            String.valueOf(rs.getLong("source_revision"))));
                },
                projectId,
                conversationId);

        Map<UUID, List<MainReferenceTurnCandidateResponse>> turnsByStage = new LinkedHashMap<>();
        jdbcTemplate.query(
                """
                SELECT t.id, t.main_stage_id, t.chapter_id, t.sequence_no, t.source_revision,
                       t.user_content_blocks::text AS user_blocks_json, t.assistant_text, t.created_at
                FROM contextflow.turns t
                JOIN contextflow.main_stages ms
                  ON ms.project_id = t.project_id
                 AND ms.conversation_id = t.conversation_id
                 AND ms.id = t.main_stage_id
                WHERE t.project_id = ?
                  AND t.conversation_id = ?
                  AND t.sub_branch_id IS NULL
                  AND ms.status IN ('ACTIVE', 'LOCKED_READONLY')
                ORDER BY t.sequence_no ASC, t.created_at ASC
                """,
                rs -> {
                    UUID stageId = rs.getObject("main_stage_id", UUID.class);
                    String canonical =
                            formatTurnCanonical(
                                    rs.getString("user_blocks_json"),
                                    rs.getString("assistant_text"));
                    turnsByStage
                            .computeIfAbsent(stageId, ignored -> new ArrayList<>())
                            .add(
                                    new MainReferenceTurnCandidateResponse(
                                            rs.getObject("id", UUID.class),
                                            stageId,
                                            rs.getObject("chapter_id", UUID.class),
                                            rs.getLong("sequence_no"),
                                            String.valueOf(rs.getLong("source_revision")),
                                            truncateSnippet(canonical),
                                            toInstant(rs.getTimestamp("created_at"))));
                },
                projectId,
                conversationId);

        List<MainReferenceStageCandidateResponse> stageViews =
                stages.stream()
                        .map(s ->
                                new MainReferenceStageCandidateResponse(
                                        s.id(),
                                        s.parentStageId(),
                                        s.stageOrder(),
                                        s.title(),
                                        s.status(),
                                        chaptersByStage.getOrDefault(s.id(), List.of()),
                                        turnsByStage.getOrDefault(s.id(), List.of())))
                        .toList();
        return new MainReferenceCandidatesResponse(projectId, conversationId, stageViews);
    }

    public DualPaneSourceResponse loadDualPaneSource(
            UUID projectId, String sourceKind, UUID sourceId) {
        return switch (sourceKind) {
            case "MAIN_TURN" -> loadTurnSource(projectId, sourceId, false);
            case "SUB_BRANCH_TURN" -> loadTurnSource(projectId, sourceId, true);
            case "KB_ITEM" -> loadKnowledgeItemSource(projectId, sourceId);
            case "SOT_RECORD" -> loadSotSource(projectId, sourceId);
            case "CHAPTER_SUMMARY" -> loadChapterSummarySource(projectId, sourceId);
            default -> throw ApiProblem.invalid("Unsupported sourceKind: " + sourceKind);
        };
    }

    private DualPaneSourceResponse loadTurnSource(
            UUID projectId, UUID turnId, boolean expectSubBranch) {
        List<DualPaneSourceResponse> rows =
                jdbcTemplate.query(
                        """
                        SELECT t.id, t.project_id, t.conversation_id, t.main_stage_id,
                               t.sub_branch_id, t.chapter_id,
                               t.user_content_blocks::text AS user_blocks_json,
                               t.assistant_text, t.source_revision, t.created_at,
                               c.status AS conv_status, ms.status AS stage_status,
                               sb.status AS branch_status
                        FROM contextflow.turns t
                        JOIN contextflow.conversations c
                          ON c.project_id = t.project_id AND c.id = t.conversation_id
                        JOIN contextflow.main_stages ms
                          ON ms.project_id = t.project_id AND ms.conversation_id = t.conversation_id
                         AND ms.id = t.main_stage_id
                        LEFT JOIN contextflow.sub_branches sb
                          ON sb.project_id = t.project_id AND sb.conversation_id = t.conversation_id
                         AND sb.main_stage_id = t.main_stage_id AND sb.id = t.sub_branch_id
                        WHERE t.project_id = ?
                          AND t.id = ?
                          AND (CASE WHEN ? THEN t.sub_branch_id IS NOT NULL ELSE t.sub_branch_id IS NULL END)
                        LIMIT 1
                        """,
                        (rs, rowNum) -> {
                            String convStatus = rs.getString("conv_status");
                            String stageStatus = rs.getString("stage_status");
                            String branchStatus = rs.getString("branch_status");
                            if ("DELETING".equals(convStatus)
                                    || "DELETING".equals(stageStatus)
                                    || "DELETION_PREPARING".equals(stageStatus)
                                    || "DELETING".equals(branchStatus)) {
                                throw sourceDeleted(null);
                            }
                            return new DualPaneSourceResponse(
                                    expectSubBranch ? "SUB_BRANCH_TURN" : "MAIN_TURN",
                                    rs.getObject("id", UUID.class),
                                    rs.getObject("project_id", UUID.class),
                                    rs.getObject("conversation_id", UUID.class),
                                    rs.getObject("main_stage_id", UUID.class),
                                    rs.getObject("sub_branch_id", UUID.class),
                                    rs.getObject("chapter_id", UUID.class),
                                    null,
                                    formatTurnCanonical(
                                            rs.getString("user_blocks_json"),
                                            rs.getString("assistant_text")),
                                    String.valueOf(rs.getLong("source_revision")),
                                    "AVAILABLE",
                                    null,
                                    "AVAILABLE",
                                    toInstant(rs.getTimestamp("created_at")));
                        },
                        projectId,
                        turnId,
                        expectSubBranch);
        if (!rows.isEmpty()) {
            return rows.getFirst();
        }
        throw findTombstone(projectId, "TURN", turnId)
                .map(this::sourceDeleted)
                .orElseGet(ApiProblem::missing);
    }

    private DualPaneSourceResponse loadKnowledgeItemSource(UUID projectId, UUID itemId) {
        List<DualPaneSourceResponse> rows =
                jdbcTemplate.query(
                        """
                        SELECT ki.id, ki.project_id, ki.source_conversation_id, ki.source_stage_id,
                               ki.source_branch_id, ki.title, ki.content, ki.source_revision,
                               ki.is_active, ki.soft_deleted_at, ki.updated_at,
                               CASE
                                   WHEN ki.source_tombstone_id IS NOT NULL OR qr.link_status = 'UNAVAILABLE'
                                       THEN 'UNAVAILABLE'
                                   ELSE 'AVAILABLE'
                               END AS source_link_status
                        FROM contextflow.knowledge_items ki
                        LEFT JOIN contextflow.turn_quote_references qr
                          ON qr.project_id = ki.project_id AND qr.id = ki.promoted_from_quote_ref_id
                        WHERE ki.project_id = ? AND ki.id = ?
                        LIMIT 1
                        """,
                        (rs, rowNum) -> {
                            boolean active = rs.getBoolean("is_active");
                            Timestamp deletedAt = rs.getTimestamp("soft_deleted_at");
                            if (!active || deletedAt != null) {
                                TombstoneRow tombstone =
                                        findTombstone(projectId, "KB_ITEM", itemId).orElse(null);
                                throw sourceDeleted(tombstone);
                            }
                            return new DualPaneSourceResponse(
                                    "KB_ITEM",
                                    rs.getObject("id", UUID.class),
                                    rs.getObject("project_id", UUID.class),
                                    rs.getObject("source_conversation_id", UUID.class),
                                    rs.getObject("source_stage_id", UUID.class),
                                    rs.getObject("source_branch_id", UUID.class),
                                    null,
                                    rs.getString("title"),
                                    rs.getString("content"),
                                    String.valueOf(rs.getLong("source_revision")),
                                    "AVAILABLE",
                                    null,
                                    rs.getString("source_link_status"),
                                    toInstant(rs.getTimestamp("updated_at")));
                        },
                        projectId,
                        itemId);
        if (!rows.isEmpty()) {
            return rows.getFirst();
        }
        throw findTombstone(projectId, "KB_ITEM", itemId)
                .map(this::sourceDeleted)
                .orElseGet(ApiProblem::missing);
    }

    private DualPaneSourceResponse loadSotSource(UUID projectId, UUID decisionId) {
        List<DualPaneSourceResponse> rows =
                jdbcTemplate.query(
                        """
                        SELECT sd.id, sd.project_id, sd.title, sd.scope_description,
                               sd.decision_content, sd.rationale, sd.status,
                               sd.source_revision, sd.updated_at,
                               CASE
                                   WHEN EXISTS (
                                       SELECT 1
                                       FROM contextflow.sot_decision_evidences ev
                                       WHERE ev.project_id = sd.project_id
                                         AND ev.decision_id = sd.id
                                         AND ev.evidence_status = 'AVAILABLE'
                                   ) THEN 'AVAILABLE'
                                   ELSE 'UNAVAILABLE'
                               END AS source_link_status
                        FROM contextflow.sot_decisions sd
                        WHERE sd.project_id = ? AND sd.id = ?
                        LIMIT 1
                        """,
                        (rs, rowNum) -> {
                            String status = rs.getString("status");
                            if ("REVOKED".equals(status)) {
                                throw sourceDeleted(null);
                            }
                            StringBuilder content = new StringBuilder();
                            content.append('[')
                                    .append(status)
                                    .append("] ")
                                    .append(rs.getString("title"));
                            String scope = rs.getString("scope_description");
                            if (scope != null && !scope.isBlank()) {
                                content.append(" (Scope: ").append(scope).append(')');
                            }
                            content.append(": ").append(rs.getString("decision_content"));
                            String rationale = rs.getString("rationale");
                            if (rationale != null && !rationale.isBlank()) {
                                content.append("\nRationale: ").append(rationale);
                            }
                            return new DualPaneSourceResponse(
                                    "SOT_RECORD",
                                    rs.getObject("id", UUID.class),
                                    rs.getObject("project_id", UUID.class),
                                    null,
                                    null,
                                    null,
                                    null,
                                    rs.getString("title"),
                                    content.toString(),
                                    String.valueOf(rs.getLong("source_revision")),
                                    "AVAILABLE",
                                    status,
                                    rs.getString("source_link_status"),
                                    toInstant(rs.getTimestamp("updated_at")));
                        },
                        projectId,
                        decisionId);
        return rows.stream().findFirst().orElseThrow(ApiProblem::missing);
    }

    private DualPaneSourceResponse loadChapterSummarySource(UUID projectId, UUID summaryId) {
        List<DualPaneSourceResponse> rows =
                jdbcTemplate.query(
                        """
                        SELECT cs.id, cs.project_id, cs.conversation_id, cs.main_stage_id,
                               cs.chapter_id, ch.title, cs.summary_text, cs.approval_status,
                               cs.source_revision_snapshot, cs.created_at,
                               c.status AS conv_status, ms.status AS stage_status
                        FROM contextflow.chapter_summaries cs
                        JOIN contextflow.chapters ch
                          ON ch.project_id = cs.project_id
                         AND ch.conversation_id = cs.conversation_id
                         AND ch.main_stage_id = cs.main_stage_id
                         AND ch.id = cs.chapter_id
                        JOIN contextflow.conversations c
                          ON c.project_id = cs.project_id AND c.id = cs.conversation_id
                        JOIN contextflow.main_stages ms
                          ON ms.project_id = cs.project_id AND ms.conversation_id = cs.conversation_id
                         AND ms.id = cs.main_stage_id
                        WHERE cs.project_id = ? AND cs.id = ?
                        LIMIT 1
                        """,
                        (rs, rowNum) -> {
                            String convStatus = rs.getString("conv_status");
                            String stageStatus = rs.getString("stage_status");
                            if ("DELETING".equals(convStatus)
                                    || "DELETING".equals(stageStatus)
                                    || "DELETION_PREPARING".equals(stageStatus)) {
                                throw sourceDeleted(null);
                            }
                            return new DualPaneSourceResponse(
                                    "CHAPTER_SUMMARY",
                                    rs.getObject("id", UUID.class),
                                    rs.getObject("project_id", UUID.class),
                                    rs.getObject("conversation_id", UUID.class),
                                    rs.getObject("main_stage_id", UUID.class),
                                    null,
                                    rs.getObject("chapter_id", UUID.class),
                                    rs.getString("title"),
                                    rs.getString("summary_text"),
                                    String.valueOf(rs.getLong("source_revision_snapshot")),
                                    "AVAILABLE",
                                    rs.getString("approval_status"),
                                    "AVAILABLE",
                                    toInstant(rs.getTimestamp("created_at")));
                        },
                        projectId,
                        summaryId);
        return rows.stream().findFirst().orElseThrow(ApiProblem::missing);
    }

    private Optional<TombstoneRow> findTombstone(
            UUID projectId, String objectType, UUID originalObjectId) {
        List<TombstoneRow> rows =
                jdbcTemplate.query(
                        """
                        SELECT id, object_type, original_object_id, display_label, deleted_at
                        FROM contextflow.tombstones
                        WHERE project_id = ?
                          AND object_type = ?
                          AND original_object_id = ?
                        LIMIT 1
                        """,
                        (rs, rowNum) ->
                                new TombstoneRow(
                                        rs.getObject("id", UUID.class),
                                        rs.getString("object_type"),
                                        rs.getObject("original_object_id", UUID.class),
                                        rs.getString("display_label"),
                                        toInstant(rs.getTimestamp("deleted_at"))),
                        projectId,
                        objectType,
                        originalObjectId);
        return rows.stream().findFirst();
    }

    private ApiProblem sourceDeleted(TombstoneRow tombstone) {
        if (tombstone == null) {
            return new ApiProblem(ErrorCode.SOURCE_DELETED, "Source has been deleted.");
        }
        ObjectNode details = objectMapper.createObjectNode();
        details.put("tombstoneId", tombstone.id().toString());
        details.put("objectType", tombstone.objectType());
        details.put("originalObjectId", tombstone.originalObjectId().toString());
        details.put("displayLabel", tombstone.displayLabel());
        if (tombstone.deletedAt() != null) {
            details.put("deletedAt", tombstone.deletedAt().toString());
        }
        return new ApiProblem(ErrorCode.SOURCE_DELETED, "Source has been deleted.", details);
    }

    private record StageRow(
            UUID id, UUID parentStageId, int stageOrder, String title, String status) {}

    private record TombstoneRow(
            UUID id,
            String objectType,
            UUID originalObjectId,
            String displayLabel,
            Instant deletedAt) {}
}
