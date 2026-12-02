package com.contextflow.ai.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ChatRequestRepository {
    private final JdbcTemplate jdbcTemplate;

    public void insertAcceptedRequest(
            UUID requestId,
            UUID userId,
            UUID projectId,
            UUID conversationId,
            UUID mainStageId,
            UUID subBranchId,
            UUID epochId,
            String idempotencyKey,
            byte[] payloadHash,
            UUID correlationId,
            String queuedInputJson,
            String acceptedPayloadJson,
            Instant createdAt) {
        String routeKind = subBranchId == null ? "MAIN" : "SUB_BRANCH";
        UUID routeId = subBranchId == null ? mainStageId : subBranchId;
        Timestamp ts = Timestamp.from(createdAt);

        jdbcTemplate.update(
                """
                INSERT INTO contextflow.ai_requests (
                    id, user_id, project_id, conversation_id, main_stage_id, sub_branch_id,
                    route_kind, route_id, epoch_id, idempotency_key, payload_hash,
                    correlation_id, status, queued_input, last_event_id, created_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'ACCEPTED', CAST(? AS jsonb), 1, ?)
                """,
                requestId,
                userId,
                projectId,
                conversationId,
                mainStageId,
                subBranchId,
                routeKind,
                routeId,
                epochId,
                idempotencyKey,
                payloadHash,
                correlationId,
                queuedInputJson,
                ts);

        jdbcTemplate.update(
                """
                INSERT INTO contextflow.ai_request_events (
                    request_id, event_id, event_type, payload, created_at
                )
                VALUES (?, 1, 'request.accepted', CAST(? AS jsonb), ?)
                """,
                requestId,
                acceptedPayloadJson,
                ts);
    }
}
