package com.contextflow.ai.repository;

import com.contextflow.ai.service.SseEventBroadcaster;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AiRequestEventRepository {
    private final JdbcTemplate jdbcTemplate;
    private final SseEventBroadcaster broadcaster;

    public Optional<AiRequestEventRecord> appendWhileInProgress(
            UUID requestId, UUID workerToken, String eventType, String payloadJson) {
        List<AiRequestEventRecord> rows =
                jdbcTemplate.query(
                        """
                        WITH updated AS (
                            UPDATE contextflow.ai_requests
                            SET last_event_id = last_event_id + 1
                            WHERE id = ?
                                AND status = 'IN_PROGRESS'
                                AND worker_token = ?
                            RETURNING id, last_event_id
                        )
                        INSERT INTO contextflow.ai_request_events (
                            request_id, event_id, event_type, payload
                        )
                        SELECT id, last_event_id, ?, CAST(? AS jsonb)
                        FROM updated
                        RETURNING request_id, event_id, event_type, payload::text AS payload_json, created_at
                        """,
                        AiRequestEventRepository::mapRow,
                        requestId,
                        workerToken,
                        eventType,
                        payloadJson);
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        AiRequestEventRecord saved = rows.getFirst();
        broadcaster.publishAfterCommit(saved);
        return Optional.of(saved);
    }

    public List<AiRequestEventRecord> findEventsAfter(UUID requestId, long afterEventId) {
        return jdbcTemplate.query(
                """
                SELECT request_id, event_id, event_type, payload::text AS payload_json, created_at
                FROM contextflow.ai_request_events
                WHERE request_id = ? AND event_id > ?
                ORDER BY event_id ASC
                """,
                AiRequestEventRepository::mapRow,
                requestId,
                afterEventId);
    }

    public Optional<AiRequestEventRecord> findEvent(UUID requestId, long eventId) {
        List<AiRequestEventRecord> rows =
                jdbcTemplate.query(
                        """
                        SELECT request_id, event_id, event_type, payload::text AS payload_json, created_at
                        FROM contextflow.ai_request_events
                        WHERE request_id = ? AND event_id = ?
                        """,
                        AiRequestEventRepository::mapRow,
                        requestId,
                        eventId);
        return rows.stream().findFirst();
    }

    public static AiRequestEventRecord mapRow(ResultSet rs, int rowNum) throws SQLException {
        Timestamp createdAt = rs.getTimestamp("created_at");
        return AiRequestEventRecord.builder()
                .requestId(rs.getObject("request_id", UUID.class))
                .eventId(rs.getLong("event_id"))
                .eventType(rs.getString("event_type"))
                .payloadJson(rs.getString("payload_json"))
                .createdAt(createdAt != null ? createdAt.toInstant() : null)
                .build();
    }
}
