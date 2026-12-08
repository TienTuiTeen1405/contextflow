package com.contextflow.admin.encryption.repository;

import com.contextflow.admin.encryption.dto.ClaimedKekRotationJob;
import com.contextflow.admin.encryption.dto.KekRotationJobResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class KekRotationJobRepository {

    public static final String JOB_TYPE = "CREDENTIAL_KEK_ROTATION";
    private static final String TARGET_SCOPE_TYPE = "SYSTEM";

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public Optional<KekRotationJobResponse> findActiveJob() {
        List<KekRotationJobResponse> rows =
                jdbcTemplate.query(
                        """
                        SELECT id, job_type, status, result_payload::text AS result_payload,
                               error_code, created_at, updated_at, finished_at
                        FROM contextflow.ai_jobs
                        WHERE job_type = ?
                          AND status IN ('PENDING', 'PROCESSING')
                        ORDER BY created_at DESC, id DESC
                        LIMIT 1
                        """,
                        this::mapResponse,
                        JOB_TYPE);
        return rows.stream().findFirst();
    }

    public Optional<KekRotationJobResponse> findById(UUID jobId) {
        List<KekRotationJobResponse> rows =
                jdbcTemplate.query(
                        """
                        SELECT id, job_type, status, result_payload::text AS result_payload,
                               error_code, created_at, updated_at, finished_at
                        FROM contextflow.ai_jobs
                        WHERE id = ? AND job_type = ?
                        """,
                        this::mapResponse,
                        jobId,
                        JOB_TYPE);
        return rows.stream().findFirst();
    }

    public void insertPendingJob(
            UUID jobId, UUID adminUserId, UUID correlationId, String targetKekVersion) {
        String payloadJson = buildPayloadJson(targetKekVersion, null, null, null, null);
        jdbcTemplate.update(
                """
                INSERT INTO contextflow.ai_jobs (
                    id, project_id, initiated_by_user_id, correlation_id,
                    job_type, target_scope_type, target_scope_id,
                    status, result_payload, attempt_number
                )
                VALUES (?, NULL, ?, ?, ?, ?, NULL, 'PENDING', ?::jsonb, 0)
                """,
                jobId,
                adminUserId,
                correlationId,
                JOB_TYPE,
                TARGET_SCOPE_TYPE,
                payloadJson);
    }

    public Optional<ClaimedKekRotationJob> claimNextPendingJob(
            UUID workerToken, Instant leaseExpiresAt) {
        List<ClaimedKekRotationJob> rows =
                jdbcTemplate.query(
                        """
                        WITH candidate AS (
                            SELECT id
                            FROM contextflow.ai_jobs
                            WHERE job_type = ?
                              AND (
                                  status = 'PENDING'
                                  OR (status = 'PROCESSING' AND lease_expires_at < now())
                              )
                            ORDER BY created_at ASC, id ASC
                            FOR UPDATE SKIP LOCKED
                            LIMIT 1
                        )
                        UPDATE contextflow.ai_jobs j
                        SET status = 'PROCESSING',
                            worker_token = ?,
                            lease_expires_at = ?,
                            attempt_number = j.attempt_number + 1,
                            updated_at = now()
                        FROM candidate
                        WHERE j.id = candidate.id
                        RETURNING j.id, j.result_payload::text AS result_payload
                        """,
                        (rs, rowNum) -> {
                            JsonNode payload = parseJson(rs.getString("result_payload"));
                            String targetVersion =
                                    payload != null && payload.hasNonNull("targetKekVersion")
                                            ? payload.get("targetKekVersion").asText()
                                            : null;
                            return new ClaimedKekRotationJob(
                                    rs.getObject("id", UUID.class), workerToken, targetVersion);
                        },
                        JOB_TYPE,
                        workerToken,
                        Timestamp.from(leaseExpiresAt));
        return rows.stream().findFirst();
    }

    public void completeJob(
            UUID jobId,
            UUID workerToken,
            String targetKekVersion,
            int total,
            int rewrapped,
            int blocked,
            int skipped) {
        String payloadJson = buildPayloadJson(targetKekVersion, total, rewrapped, blocked, skipped);
        jdbcTemplate.update(
                """
                UPDATE contextflow.ai_jobs
                SET status = 'COMPLETED',
                    result_payload = ?::jsonb,
                    worker_token = NULL,
                    lease_expires_at = NULL,
                    error_code = NULL,
                    finished_at = now(),
                    updated_at = now()
                WHERE id = ? AND worker_token = ? AND status = 'PROCESSING'
                """,
                payloadJson,
                jobId,
                workerToken);
    }

    public void failJob(UUID jobId, UUID workerToken, String errorCode, String targetKekVersion) {
        String payloadJson = buildPayloadJson(targetKekVersion, null, null, null, null);
        jdbcTemplate.update(
                """
                UPDATE contextflow.ai_jobs
                SET status = 'FAILED',
                    result_payload = ?::jsonb,
                    worker_token = NULL,
                    lease_expires_at = NULL,
                    error_code = ?,
                    finished_at = now(),
                    updated_at = now()
                WHERE id = ? AND worker_token = ? AND status = 'PROCESSING'
                """,
                payloadJson,
                errorCode,
                jobId,
                workerToken);
    }

    private KekRotationJobResponse mapResponse(ResultSet rs, int rowNum) throws SQLException {
        JsonNode payload = parseJson(rs.getString("result_payload"));
        Timestamp finished = rs.getTimestamp("finished_at");
        return KekRotationJobResponse.builder()
                .jobId(rs.getObject("id", UUID.class))
                .jobType(rs.getString("job_type"))
                .status(rs.getString("status"))
                .targetKekVersion(readText(payload, "targetKekVersion"))
                .total(readInt(payload, "total"))
                .rewrapped(readInt(payload, "rewrapped"))
                .blocked(readInt(payload, "blocked"))
                .skipped(readInt(payload, "skipped"))
                .errorCode(rs.getString("error_code"))
                .createdAt(rs.getTimestamp("created_at").toInstant())
                .updatedAt(rs.getTimestamp("updated_at").toInstant())
                .finishedAt(finished == null ? null : finished.toInstant())
                .build();
    }

    private String buildPayloadJson(
            String targetKekVersion,
            Integer total,
            Integer rewrapped,
            Integer blocked,
            Integer skipped) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (targetKekVersion != null) {
            map.put("targetKekVersion", targetKekVersion);
        }
        if (total != null) {
            map.put("total", total);
        }
        if (rewrapped != null) {
            map.put("rewrapped", rewrapped);
        }
        if (blocked != null) {
            map.put("blocked", blocked);
        }
        if (skipped != null) {
            map.put("skipped", skipped);
        }
        try {
            return objectMapper.writeValueAsString(map);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize KEK rotation job payload.", ex);
        }
    }

    private JsonNode parseJson(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(raw);
        } catch (JsonProcessingException ignored) {
            return null;
        }
    }

    private static String readText(JsonNode node, String field) {
        if (node == null || !node.hasNonNull(field)) {
            return null;
        }
        return node.get(field).asText();
    }

    private static Integer readInt(JsonNode node, String field) {
        if (node == null || !node.hasNonNull(field) || !node.get(field).isNumber()) {
            return null;
        }
        return node.get(field).asInt();
    }
}
