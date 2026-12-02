package com.contextflow.ai.repository;

import com.contextflow.ai.dto.ContentBlockInput;
import com.contextflow.ai.service.ChatPrecheckResult.ResolvedMainRefData;
import com.contextflow.ai.service.ChatPrecheckResult.ResolvedQuoteData;
import com.contextflow.ai.service.QueuedChatInput;
import com.contextflow.ai.service.SseEventBroadcaster;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.credential.service.CredentialDispatchService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
@RequiredArgsConstructor
public class ChatWorkerRepository {
    private static final HexFormat HEX = HexFormat.of();

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;
    private final SseEventBroadcaster broadcaster;
    private final CredentialDispatchService credentialDispatchService;

    public Optional<ClaimedChatRequest> claimNextAccepted(Instant now, Duration leaseDuration) {
        return Optional.ofNullable(
                transactionTemplate.execute(status -> {
                    UUID workerToken = UUID.randomUUID();
                    Timestamp leaseExpiresAt = Timestamp.from(now.plus(leaseDuration));
                    List<ClaimedChatRequest> rows =
                            jdbcTemplate.query(
                                    """
                                    WITH candidate AS (
                                        SELECT id FROM contextflow.ai_requests
                                        WHERE status = 'ACCEPTED'
                                        ORDER BY created_at ASC, id ASC
                                        FOR UPDATE SKIP LOCKED
                                        LIMIT 1
                                    )
                                    UPDATE contextflow.ai_requests r
                                    SET status = 'IN_PROGRESS',
                                        worker_token = ?,
                                        lease_expires_at = ?
                                    FROM candidate
                                    WHERE r.id = candidate.id AND r.status = 'ACCEPTED'
                                    RETURNING r.id, r.user_id, r.project_id, r.conversation_id,
                                              r.main_stage_id, r.sub_branch_id, r.epoch_id,
                                              r.correlation_id, r.worker_token, r.created_at,
                                              r.queued_input::text AS queued_input_json
                                    """,
                                    this::mapClaimedRow,
                                    workerToken,
                                    leaseExpiresAt);
                    return rows.isEmpty() ? null : rows.getFirst();
                }));
    }

    public Optional<ClaimedChatRequest> claimSpecificAccepted(
            UUID requestId, Instant now, Duration leaseDuration) {
        return Optional.ofNullable(
                transactionTemplate.execute(status -> {
                    UUID workerToken = UUID.randomUUID();
                    Timestamp leaseExpiresAt = Timestamp.from(now.plus(leaseDuration));
                    List<ClaimedChatRequest> rows =
                            jdbcTemplate.query(
                                    """
                                    UPDATE contextflow.ai_requests
                                    SET status = 'IN_PROGRESS',
                                        worker_token = ?,
                                        lease_expires_at = ?
                                    WHERE id = ? AND status = 'ACCEPTED'
                                    RETURNING id, user_id, project_id, conversation_id,
                                              main_stage_id, sub_branch_id, epoch_id,
                                              correlation_id, worker_token, created_at,
                                              queued_input::text AS queued_input_json
                                    """,
                                    this::mapClaimedRow,
                                    workerToken,
                                    leaseExpiresAt,
                                    requestId);
                    return rows.isEmpty() ? null : rows.getFirst();
                }));
    }

    public boolean renewLease(UUID requestId, UUID workerToken, Instant newExpiresAt) {
        int updated =
                jdbcTemplate.update(
                        """
                        UPDATE contextflow.ai_requests
                        SET lease_expires_at = ?
                        WHERE id = ? AND status = 'IN_PROGRESS' AND worker_token = ?
                        """,
                        Timestamp.from(newExpiresAt),
                        requestId,
                        workerToken);
        return updated > 0;
    }

    public boolean isStillInProgressWithToken(UUID requestId, UUID workerToken) {
        Boolean active =
                jdbcTemplate.queryForObject(
                        """
                        SELECT EXISTS (
                            SELECT 1 FROM contextflow.ai_requests
                            WHERE id = ? AND status = 'IN_PROGRESS' AND worker_token = ?
                        )
                        """,
                        Boolean.class,
                        requestId,
                        workerToken);
        return Boolean.TRUE.equals(active);
    }

    public int reclaimExpiredLeases(Instant now) {
        List<AiRequestEventRecord> events =
                transactionTemplate.execute(status -> {
                    Timestamp ts = Timestamp.from(now);
                    String expiredPayloadJson =
                            serializeFailurePayloadJson(
                                    null,
                                    ErrorCode.WORKER_LEASE_EXPIRED,
                                    "Yêu cầu xử lý quá thời gian cho phép. Vui lòng thử lại.",
                                    false,
                                    null);
                    ObjectNode base = readObjectNode(expiredPayloadJson);
                    base.remove("requestId");
                    String suffixJson = writeJson(base);

                    List<AiRequestEventRecord> reclaimed =
                            jdbcTemplate.query(
                                    """
                                    WITH expired AS (
                                        SELECT id FROM contextflow.ai_requests
                                        WHERE status = 'IN_PROGRESS' AND lease_expires_at < ?
                                        ORDER BY id
                                        FOR UPDATE SKIP LOCKED
                                    ), failed AS (
                                        UPDATE contextflow.ai_requests r
                                        SET status = 'FAILED',
                                            finished_at = ?,
                                            queued_input = NULL,
                                            worker_token = NULL,
                                            lease_expires_at = NULL,
                                            error_code = 'WORKER_LEASE_EXPIRED',
                                            last_event_id = r.last_event_id + 1
                                        FROM expired
                                        WHERE r.id = expired.id AND r.status = 'IN_PROGRESS'
                                        RETURNING r.id, r.last_event_id
                                    ), inserted AS (
                                        INSERT INTO contextflow.ai_request_events (
                                            request_id, event_id, event_type, payload, created_at
                                        )
                                        SELECT id, last_event_id, 'request.failed',
                                               jsonb_build_object('requestId', id::text) || CAST(? AS jsonb),
                                               ?
                                        FROM failed
                                        RETURNING request_id, event_id, event_type,
                                                  payload::text AS payload_json, created_at
                                    )
                                    SELECT request_id, event_id, event_type, payload_json, created_at
                                    FROM inserted
                                    """,
                                    AiRequestEventRepository::mapRow,
                                    ts,
                                    ts,
                                    suffixJson,
                                    ts);
                    reclaimed.forEach(broadcaster::publishAfterCommit);
                    return reclaimed;
                });
        return events != null ? events.size() : 0;
    }

    public CommitResult commitCompletedTurnAtomically(
            ClaimedChatRequest req,
            String assistantText,
            List<Map<String, Object>> nativeOutputSteps,
            String modelUsed,
            String finishReason,
            String effectivePrivacyTier,
            String usageStatus,
            ObjectNode completedUsageNode,
            Instant finishedAt) {
        return transactionTemplate.execute(status -> {
            Optional<ErrorCode> guardError = checkLockAndGuards(req);
            if (guardError.isEmpty() && !isLockedActiveWithToken(req)) {
                return CommitResult.aborted();
            }
            if (guardError.isPresent()) {
                ErrorCode code = guardError.get();
                String msg = messageForGuardError(code);
                markFailedLocked(
                        req.getId(),
                        code,
                        serializeFailurePayloadJson(req.getId(), code, msg, false, null),
                        finishedAt);
                return CommitResult.guardFailed(code);
            }

            QueuedChatInput queued = req.getQueuedInput();
            UUID turnId = UUID.randomUUID();
            Map<String, UUID> quoteIdMap = buildQuoteIdMap(queued.getResolvedQuotes());
            List<ContentBlockInput> rewrittenBlocks =
                    rewriteBlocks(queued.getUserContentBlocks(), quoteIdMap);

            long nextSeq = findNextTurnSequence(req.getMainStageId(), req.getSubBranchId());
            long sourceRevision = 1L;
            Timestamp finTs = Timestamp.from(finishedAt);

            jdbcTemplate.update(
                    """
                    INSERT INTO contextflow.turns (
                        id, project_id, conversation_id, main_stage_id, sub_branch_id,
                        request_id, sequence_no, source_revision, user_content_blocks,
                        assistant_text, created_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), ?, ?)
                    """,
                    turnId,
                    req.getProjectId(),
                    req.getConversationId(),
                    req.getMainStageId(),
                    req.getSubBranchId(),
                    req.getId(),
                    nextSeq,
                    sourceRevision,
                    writeJson(rewrittenBlocks),
                    assistantText != null ? assistantText : "",
                    finTs);

            insertQuoteReferences(req, turnId, quoteIdMap, finTs);
            insertMainReferences(req, turnId, queued.getResolvedMainReferences(), finTs);
            insertContinuityEntry(req, turnId, nativeOutputSteps);

            ObjectNode completedPayload = objectMapper.createObjectNode();
            completedPayload.put("requestId", req.getId().toString());
            completedPayload.put("turnId", turnId.toString());
            completedPayload.put("sequenceNo", nextSeq);
            completedPayload.put("sourceRevision", sourceRevision);
            completedPayload.put("finishReason", finishReason != null ? finishReason : "STOP");
            completedPayload.put("modelUsed", modelUsed);
            completedPayload.put("effectivePrivacyTier", effectivePrivacyTier);
            completedPayload.put("usageStatus", usageStatus);
            completedPayload.set("usage", completedUsageNode);

            AiRequestEventRecord completedEvent =
                    markCompletedLocked(req.getId(), writeJson(completedPayload), finTs);
            broadcaster.publishAfterCommit(completedEvent);

            return CommitResult.committed(
                    CommitOutcome.builder()
                            .turnId(turnId)
                            .sequenceNo(nextSeq)
                            .sourceRevision(sourceRevision)
                            .rewrittenBlocks(rewrittenBlocks)
                            .quoteIdByClientRef(quoteIdMap)
                            .completedEvent(completedEvent)
                            .build());
        });
    }

    public Optional<AiRequestEventRecord> markFailedWhileInProgress(
            UUID requestId,
            UUID workerToken,
            ErrorCode errorCode,
            String userMessage,
            boolean retryable,
            Integer retryAfterSeconds,
            Instant finishedAt) {
        return Optional.ofNullable(
                transactionTemplate.execute(status -> {
                    List<String> rows =
                            jdbcTemplate.query(
                                    """
                                    SELECT status, worker_token::text AS token
                                    FROM contextflow.ai_requests
                                    WHERE id = ?
                                    FOR UPDATE
                                    """,
                                    (rs, idx) ->
                                            rs.getString("status") + "|" + rs.getString("token"),
                                    requestId);
                    if (rows.isEmpty()) {
                        return null;
                    }
                    String[] parts = rows.getFirst().split("\\|", 2);
                    if (!"IN_PROGRESS".equals(parts[0])
                            || !workerToken.toString().equals(parts[1])) {
                        return null;
                    }
                    String payloadJson =
                            serializeFailurePayloadJson(
                                    requestId,
                                    errorCode,
                                    userMessage,
                                    retryable,
                                    retryAfterSeconds);
                    return markFailedLocked(requestId, errorCode, payloadJson, finishedAt);
                }));
    }

    private boolean isLockedActiveWithToken(ClaimedChatRequest req) {
        List<String> rows =
                jdbcTemplate.query(
                        """
                        SELECT status, worker_token::text AS token
                        FROM contextflow.ai_requests
                        WHERE id = ?
                        FOR UPDATE
                        """,
                        (rs, idx) -> rs.getString("status") + "|" + rs.getString("token"),
                        req.getId());
        if (rows.isEmpty()) {
            return false;
        }
        String[] parts = rows.getFirst().split("\\|", 2);
        return "IN_PROGRESS".equals(parts[0]) && req.getWorkerToken().toString().equals(parts[1]);
    }

    private Optional<ErrorCode> checkLockAndGuards(ClaimedChatRequest req) {
        if (!isLockedActiveWithToken(req)) {
            return Optional.empty();
        }
        String projectStatus =
                findLockedStatus("contextflow.projects", req.getProjectId(), "DELETED");
        if (!"ACTIVE".equals(projectStatus)) {
            return Optional.of(ErrorCode.PROJECT_DELETING);
        }

        String conversationStatus =
                findLockedStatus("contextflow.conversations", req.getConversationId(), "DELETED");
        if (!"ACTIVE".equals(conversationStatus)) {
            return Optional.of(ErrorCode.CHAT_SCOPE_LOCKED);
        }

        String stageStatus =
                findLockedStatus(
                        "contextflow.main_stages", req.getMainStageId(), "DELETED");
        if (!"ACTIVE".equals(stageStatus)
                && !(req.getSubBranchId() != null && "LOCKED_READONLY".equals(stageStatus))) {
            return Optional.of(ErrorCode.CHAT_SCOPE_LOCKED);
        }

        if (req.getSubBranchId() != null) {
            String branchStatus =
                    findLockedStatus(
                            "contextflow.sub_branches", req.getSubBranchId(), "LOCKED_READONLY");
            if (!"ACTIVE".equals(branchStatus)) {
                return Optional.of(ErrorCode.CHAT_SCOPE_LOCKED);
            }
        }

        String epochStatus =
                findLockedStatus("contextflow.continuity_epochs", req.getEpochId(), "INVALIDATED");
        if (!"ACTIVE".equals(epochStatus)) {
            return Optional.of(ErrorCode.PROVIDER_UNAVAILABLE);
        }

        QueuedChatInput queued = req.getQueuedInput();
        boolean credOk =
                credentialDispatchService.isUserCredentialCommittable(
                        req.getUserId(),
                        queued.getUserCredentialId(),
                        queued.getUserCredentialVersion());
        if (!credOk) {
            return Optional.of(ErrorCode.USER_CREDENTIAL_UNAVAILABLE);
        }
        return Optional.empty();
    }

    private String findLockedStatus(String qualifiedTable, UUID id, String fallback) {
        return jdbcTemplate
                .query(
                        "SELECT status FROM " + qualifiedTable + " WHERE id = ? FOR UPDATE",
                        (rs, idx) -> rs.getString("status"),
                        id)
                .stream()
                .findFirst()
                .orElse(fallback);
    }

    private long findNextTurnSequence(UUID mainStageId, UUID subBranchId) {
        Long next =
                jdbcTemplate.queryForObject(
                        """
                        SELECT COALESCE(MAX(sequence_no), 0) + 1
                        FROM contextflow.turns
                        WHERE main_stage_id = ?
                            AND sub_branch_id IS NOT DISTINCT FROM ?
                        """,
                        Long.class,
                        mainStageId,
                        subBranchId);
        return next != null ? next : 1L;
    }

    private void insertQuoteReferences(
            ClaimedChatRequest req,
            UUID turnId,
            Map<String, UUID> quoteIdMap,
            Timestamp createdAt) {
        for (ResolvedQuoteData q : req.getQueuedInput().getResolvedQuotes()) {
            UUID quoteRowId = quoteIdMap.get(q.getQuoteRefId());
            ObjectNode locator = objectMapper.createObjectNode();
            locator.put("charStart", q.getCharStart());
            locator.put("charEnd", q.getCharEnd());
            locator.put("prefixAnchor", q.getPrefixAnchor());
            locator.put("suffixAnchor", q.getSuffixAnchor());

            jdbcTemplate.update(
                    """
                    INSERT INTO contextflow.turn_quote_references (
                        id, project_id, conversation_id, turn_id, source_kind, source_id,
                        source_revision, locator, content_hash, snapshot_text,
                        exclude_from_auto_kb, link_status, created_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), ?, ?, ?, 'AVAILABLE', ?)
                    """,
                    quoteRowId,
                    req.getProjectId(),
                    req.getConversationId(),
                    turnId,
                    q.getSourceKind().name(),
                    q.getSourceId(),
                    q.getSourceRevision(),
                    writeJson(locator),
                    HEX.parseHex(q.getContentHashSha256Hex()),
                    q.getSnapshotText(),
                    q.isExcludeFromAutoKb(),
                    createdAt);
        }
    }

    private void insertMainReferences(
            ClaimedChatRequest req,
            UUID turnId,
            List<ResolvedMainRefData> refs,
            Timestamp createdAt) {
        for (ResolvedMainRefData ref : refs) {
            jdbcTemplate.update(
                    """
                    INSERT INTO contextflow.turn_main_references (
                        id, project_id, conversation_id, turn_id, granularity,
                        target_stage_id, target_chapter_id, target_turn_id,
                        display_label, link_status, created_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'AVAILABLE', ?)
                    """,
                    UUID.randomUUID(),
                    req.getProjectId(),
                    req.getConversationId(),
                    turnId,
                    ref.getGranularity().name(),
                    ref.getTargetStageId(),
                    ref.getTargetChapterId(),
                    ref.getTargetTurnId(),
                    ref.getDisplayLabel(),
                    createdAt);
        }
    }

    private void insertContinuityEntry(
            ClaimedChatRequest req, UUID turnId, List<Map<String, Object>> nativeOutputSteps) {
        Long ordinal =
                jdbcTemplate.queryForObject(
                        """
                        SELECT COALESCE(MAX(ordinal), 0) + 1
                        FROM contextflow.continuity_turn_entries
                        WHERE epoch_id = ?
                        """,
                        Long.class,
                        req.getEpochId());
        List<Map<String, Object>> steps = nativeOutputSteps != null ? nativeOutputSteps : List.of();
        jdbcTemplate.update(
                """
                INSERT INTO contextflow.continuity_turn_entries (
                    project_id, conversation_id, epoch_id, ordinal, turn_id, native_output_steps
                )
                VALUES (?, ?, ?, ?, ?, CAST(? AS json))
                """,
                req.getProjectId(),
                req.getConversationId(),
                req.getEpochId(),
                ordinal != null ? ordinal : 1L,
                turnId,
                writeJson(steps));
    }

    private AiRequestEventRecord markCompletedLocked(
            UUID requestId, String payloadJson, Timestamp finishedAt) {
        List<AiRequestEventRecord> rows =
                jdbcTemplate.query(
                        """
                        WITH updated AS (
                            UPDATE contextflow.ai_requests
                            SET status = 'COMPLETED',
                                finished_at = ?,
                                queued_input = NULL,
                                worker_token = NULL,
                                lease_expires_at = NULL,
                                error_code = NULL,
                                last_event_id = last_event_id + 1
                            WHERE id = ?
                            RETURNING id, last_event_id
                        )
                        INSERT INTO contextflow.ai_request_events (
                            request_id, event_id, event_type, payload, created_at
                        )
                        SELECT id, last_event_id, 'assistant.completed', CAST(? AS jsonb), ?
                        FROM updated
                        RETURNING request_id, event_id, event_type, payload::text AS payload_json, created_at
                        """,
                        AiRequestEventRepository::mapRow,
                        finishedAt,
                        requestId,
                        payloadJson,
                        finishedAt);
        return rows.getFirst();
    }

    private AiRequestEventRecord markFailedLocked(
            UUID requestId, ErrorCode errorCode, String payloadJson, Instant finishedAt) {
        Timestamp ts = Timestamp.from(finishedAt);
        List<AiRequestEventRecord> rows =
                jdbcTemplate.query(
                        """
                        WITH updated AS (
                            UPDATE contextflow.ai_requests
                            SET status = 'FAILED',
                                finished_at = ?,
                                queued_input = NULL,
                                worker_token = NULL,
                                lease_expires_at = NULL,
                                error_code = ?,
                                last_event_id = last_event_id + 1
                            WHERE id = ?
                            RETURNING id, last_event_id
                        )
                        INSERT INTO contextflow.ai_request_events (
                            request_id, event_id, event_type, payload, created_at
                        )
                        SELECT id, last_event_id, 'request.failed', CAST(? AS jsonb), ?
                        FROM updated
                        RETURNING request_id, event_id, event_type, payload::text AS payload_json, created_at
                        """,
                        AiRequestEventRepository::mapRow,
                        ts,
                        errorCode.name(),
                        requestId,
                        payloadJson,
                        ts);
        AiRequestEventRecord saved = rows.getFirst();
        broadcaster.publishAfterCommit(saved);
        return saved;
    }

    private ClaimedChatRequest mapClaimedRow(java.sql.ResultSet rs, int idx)
            throws java.sql.SQLException {
        QueuedChatInput queued;
        try {
            queued =
                    objectMapper.readValue(
                            rs.getString("queued_input_json"), QueuedChatInput.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Corrupted queued_input on ai_requests.", ex);
        }
        return ClaimedChatRequest.builder()
                .id(rs.getObject("id", UUID.class))
                .userId(rs.getObject("user_id", UUID.class))
                .projectId(rs.getObject("project_id", UUID.class))
                .conversationId(rs.getObject("conversation_id", UUID.class))
                .mainStageId(rs.getObject("main_stage_id", UUID.class))
                .subBranchId(rs.getObject("sub_branch_id", UUID.class))
                .epochId(rs.getObject("epoch_id", UUID.class))
                .correlationId(rs.getObject("correlation_id", UUID.class))
                .workerToken(rs.getObject("worker_token", UUID.class))
                .createdAt(rs.getTimestamp("created_at").toInstant())
                .queuedInput(queued)
                .build();
    }

    private static Map<String, UUID> buildQuoteIdMap(List<ResolvedQuoteData> quotes) {
        Map<String, UUID> map = new LinkedHashMap<>();
        for (ResolvedQuoteData q : quotes) {
            map.put(q.getQuoteRefId(), UUID.randomUUID());
        }
        return map;
    }

    private static List<ContentBlockInput> rewriteBlocks(
            List<ContentBlockInput> original, Map<String, UUID> quoteIdMap) {
        List<ContentBlockInput> rewritten = new ArrayList<>(original.size());
        for (ContentBlockInput block : original) {
            if ("QUOTE_REF".equals(block.getType())
                    && quoteIdMap.containsKey(block.getQuoteRefId())) {
                rewritten.add(
                        ContentBlockInput.quoteRef(
                                quoteIdMap.get(block.getQuoteRefId()).toString()));
            } else {
                rewritten.add(block);
            }
        }
        return rewritten;
    }

    private String serializeFailurePayloadJson(
            UUID requestId,
            ErrorCode errorCode,
            String message,
            boolean retryable,
            Integer retryAfterSeconds) {
        ObjectNode node = objectMapper.createObjectNode();
        if (requestId != null) {
            node.put("requestId", requestId.toString());
        }
        node.put("errorCode", errorCode.name());
        node.put("message", message);
        node.put("retryable", retryable);
        if (retryAfterSeconds != null) {
            node.put("retryAfterSeconds", retryAfterSeconds);
        } else {
            node.putNull("retryAfterSeconds");
        }
        return writeJson(node);
    }

    private static String messageForGuardError(ErrorCode code) {
        return switch (code) {
            case PROJECT_DELETING -> "Dự án đang được xóa nên không thể hoàn tất phản hồi.";
            case CHAT_SCOPE_LOCKED -> "Phạm vi trò chuyện đã bị khóa trước khi hoàn tất phản hồi.";
            case USER_CREDENTIAL_UNAVAILABLE ->
                    "Khóa API của bạn đã bị thu hồi hoặc xóa trước khi hoàn tất phản hồi.";
            default -> "Phiên liên tục của cuộc trò chuyện đã thay đổi. Vui lòng gửi lại tin nhắn.";
        };
    }

    private ObjectNode readObjectNode(String rawJson) {
        try {
            return (ObjectNode) objectMapper.readTree(rawJson);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Invalid JSON node.", ex);
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to serialize chat worker payload.", ex);
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CommitResult {
        private boolean committed;
        private ErrorCode guardErrorCode;
        private CommitOutcome outcome;

        public static CommitResult committed(CommitOutcome outcome) {
            return CommitResult.builder().committed(true).outcome(outcome).build();
        }

        public static CommitResult aborted() {
            return CommitResult.builder().committed(false).build();
        }

        public static CommitResult guardFailed(ErrorCode code) {
            return CommitResult.builder().committed(false).guardErrorCode(code).build();
        }
    }
}
