package com.contextflow.ai.repository;

import com.contextflow.ai.dto.RequestStatusResponse;
import com.contextflow.common.api.ErrorCode;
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

    public Optional<OwnedRequestStatusRow> findOwnedRequestStatus(UUID requestId, UUID userId) {
        List<OwnedRequestStatusRow> rows =
                jdbcTemplate.query(
                        """
                        SELECT r.id, r.status, p.status AS project_status, r.last_event_id,
                               r.error_code, r.created_at, r.finished_at, t.id AS turn_id
                        FROM contextflow.ai_requests r
                        JOIN contextflow.projects p ON p.id = r.project_id
                        LEFT JOIN contextflow.turns t ON t.request_id = r.id
                        WHERE r.id = ? AND r.user_id = ? AND p.owner_user_id = ?
                        """,
                        (rs, idx) -> {
                            String err = rs.getString("error_code");
                            Timestamp fin = rs.getTimestamp("finished_at");
                            return OwnedRequestStatusRow.builder()
                                    .projectStatus(rs.getString("project_status"))
                                    .response(
                                            RequestStatusResponse.builder()
                                                    .requestId(rs.getObject("id", UUID.class))
                                                    .status(rs.getString("status"))
                                                    .turnId(rs.getObject("turn_id", UUID.class))
                                                    .lastEventId(rs.getLong("last_event_id"))
                                                    .errorCode(
                                                            err != null && !err.isBlank()
                                                                    ? ErrorCode.valueOf(err)
                                                                    : null)
                                                    .createdAt(
                                                            rs.getTimestamp("created_at")
                                                                    .toInstant())
                                                    .finishedAt(
                                                            fin != null ? fin.toInstant() : null)
                                                    .build())
                                    .build();
                        },
                        requestId,
                        userId,
                        userId);
        return rows.stream().findFirst();
    }

    public Optional<LockedRequestForCancel> lockOwnedRequestForCancel(UUID requestId, UUID userId) {
        List<LockedRequestForCancel> rows =
                jdbcTemplate.query(
                        """
                        SELECT r.id, r.status, p.status AS project_status
                        FROM contextflow.ai_requests r
                        JOIN contextflow.projects p ON p.id = r.project_id
                        WHERE r.id = ? AND r.user_id = ? AND p.owner_user_id = ?
                        FOR UPDATE OF r
                        """,
                        (rs, idx) ->
                                LockedRequestForCancel.builder()
                                        .id(rs.getObject("id", UUID.class))
                                        .status(rs.getString("status"))
                                        .projectStatus(rs.getString("project_status"))
                                        .build(),
                        requestId,
                        userId,
                        userId);
        return rows.stream().findFirst();
    }

    public long markCancelledAndAppendEvent(UUID requestId, String reason, Instant finishedAt) {
        Timestamp ts = Timestamp.from(finishedAt);
        Long eventId =
                jdbcTemplate.queryForObject(
                        """
                        UPDATE contextflow.ai_requests
                        SET status = 'CANCELLED',
                            finished_at = ?,
                            queued_input = NULL,
                            worker_token = NULL,
                            lease_expires_at = NULL,
                            error_code = NULL,
                            last_event_id = last_event_id + 1
                        WHERE id = ? AND status IN ('ACCEPTED', 'IN_PROGRESS')
                        RETURNING last_event_id
                        """,
                        Long.class,
                        ts,
                        requestId);
        if (eventId != null) {
            jdbcTemplate.update(
                    """
                    INSERT INTO contextflow.ai_request_events (
                        request_id, event_id, event_type, payload, created_at
                    )
                    VALUES (
                        ?, ?, 'request.cancelled',
                        jsonb_build_object('requestId', ?::text, 'reason', ?),
                        ?
                    )
                    """,
                    requestId,
                    eventId,
                    requestId.toString(),
                    reason,
                    ts);
            return eventId;
        }
        return -1L;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OwnedRequestStatusRow {
        private String projectStatus;
        private RequestStatusResponse response;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LockedRequestForCancel {
        private UUID id;
        private String status;
        private String projectStatus;
    }
}
