package com.contextflow.common.idempotency;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class OperationReceiptRepository {
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public Optional<OperationReceiptRecord> findActive(
            UUID userId, String operationScope, String idempotencyKey, Instant now) {
        List<OperationReceiptRecord> rows =
                jdbcTemplate.query(
                        """
                        SELECT id, user_id, project_id, operation_scope, idempotency_key,
                               payload_hash, response_status, result_ref::text AS result_ref_json,
                               created_at, expires_at
                        FROM contextflow.operation_receipts
                        WHERE user_id = ?
                          AND operation_scope = ?
                          AND idempotency_key = ?
                          AND expires_at > ?
                        """,
                        this::mapRow,
                        userId,
                        operationScope,
                        idempotencyKey,
                        Timestamp.from(now));
        return rows.stream().findFirst();
    }

    public int deleteExpired(
            UUID userId, String operationScope, String idempotencyKey, Instant now) {
        return jdbcTemplate.update(
                """
                DELETE FROM contextflow.operation_receipts
                WHERE user_id = ?
                  AND operation_scope = ?
                  AND idempotency_key = ?
                  AND expires_at <= ?
                """,
                userId,
                operationScope,
                idempotencyKey,
                Timestamp.from(now));
    }

    public boolean insertIfAbsent(OperationReceiptRecord receipt, String resultRefJson) {
        int inserted =
                jdbcTemplate.update(
                        """
                        INSERT INTO contextflow.operation_receipts (
                            id, user_id, project_id, operation_scope, idempotency_key,
                            payload_hash, response_status, result_ref, created_at, expires_at
                        )
                        VALUES (?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), ?, ?)
                        ON CONFLICT (user_id, operation_scope, idempotency_key) DO NOTHING
                        """,
                        receipt.getId(),
                        receipt.getUserId(),
                        receipt.getProjectId(),
                        receipt.getOperationScope(),
                        receipt.getIdempotencyKey(),
                        receipt.getPayloadHash(),
                        receipt.getResponseStatus(),
                        resultRefJson,
                        Timestamp.from(receipt.getCreatedAt()),
                        Timestamp.from(receipt.getExpiresAt()));
        return inserted > 0;
    }

    private OperationReceiptRecord mapRow(ResultSet rs, int rowNum) throws SQLException {
        return OperationReceiptRecord.builder()
                .id(rs.getObject("id", UUID.class))
                .userId(rs.getObject("user_id", UUID.class))
                .projectId(rs.getObject("project_id", UUID.class))
                .operationScope(rs.getString("operation_scope"))
                .idempotencyKey(rs.getString("idempotency_key"))
                .payloadHash(rs.getBytes("payload_hash"))
                .responseStatus(rs.getInt("response_status"))
                .resultRef(parseJson(rs.getString("result_ref_json")))
                .createdAt(rs.getTimestamp("created_at").toInstant())
                .expiresAt(rs.getTimestamp("expires_at").toInstant())
                .build();
    }

    private JsonNode parseJson(String raw) {
        try {
            return objectMapper.readTree(raw);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Invalid JSON in operation_receipts.result_ref", ex);
        }
    }
}
