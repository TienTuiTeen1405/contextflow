package com.contextflow.project.deletion.repository;

import com.contextflow.ai.repository.GenerationJob;
import com.contextflow.ai.service.GenerationTask;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DeletionJobRepository {
    private static final String CLEANUP_JOB_TYPE = "PROJECT_DELETION_CLEANUP";
    private static final String CONDENSATION_JOB_TYPE = "MAIN_STAGE_CONDENSATION";

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public UUID insertCleanupJob(UUID jobId, UUID projectId, UUID userId, UUID sessionId) {
        ObjectNode payload =
                mapper.createObjectNode().put("deletionSessionId", sessionId.toString());
        jdbc.update(
                """
                INSERT INTO contextflow.ai_jobs (
                    id, project_id, initiated_by_user_id, correlation_id, job_type,
                    target_scope_type, target_scope_id, status, result_payload
                ) VALUES (?, ?, ?, ?, ?, 'PROJECT', ?, 'PENDING', CAST(? AS jsonb))
                """,
                jobId,
                projectId,
                userId,
                UUID.randomUUID(),
                CLEANUP_JOB_TYPE,
                projectId,
                payload.toString());
        return jobId;
    }

    public UUID insertCondensationJob(
            UUID jobId,
            UUID projectId,
            UUID userId,
            UUID stageId,
            ObjectNode payload,
            byte[] fingerprint) {
        return insertCondensationJobWithStatus(
                jobId, projectId, userId, stageId, "PENDING", null, payload, fingerprint);
    }

    public UUID insertCondensationJobWithStatus(
            UUID jobId,
            UUID projectId,
            UUID userId,
            UUID stageId,
            String status,
            String errorCode,
            ObjectNode payload,
            byte[] fingerprint) {
        jdbc.update(
                """
                INSERT INTO contextflow.ai_jobs (
                    id, project_id, initiated_by_user_id, correlation_id, job_type,
                    target_scope_type, target_scope_id, status, error_code,
                    result_payload, source_fingerprint,
                    finished_at
                ) VALUES (
                    ?, ?, ?, ?, ?, 'MAIN_STAGE', ?, ?, ?,
                    CAST(? AS jsonb), ?,
                    CASE WHEN ? IN ('COMPLETED','FAILED','CANCELLED') THEN now() ELSE NULL END
                )
                """,
                jobId,
                projectId,
                userId,
                UUID.randomUUID(),
                CONDENSATION_JOB_TYPE,
                stageId,
                status,
                errorCode,
                payload.toString(),
                fingerprint,
                status);
        return jobId;
    }

    public Optional<GenerationJob> claimNextCleanupJob() {
        jdbc.update(
                """
                UPDATE contextflow.ai_jobs
                SET status = 'FAILED', error_code = 'WORKER_LEASE_EXPIRED',
                    worker_token = NULL, lease_expires_at = NULL, finished_at = now(), updated_at = now()
                WHERE job_type = ? AND status = 'PROCESSING' AND lease_expires_at <= now()
                """,
                CLEANUP_JOB_TYPE);
        return jdbc
                .query(
                        """
                        WITH next AS (
                            SELECT id FROM contextflow.ai_jobs
                            WHERE job_type = ? AND status = 'PENDING'
                            ORDER BY created_at, id
                            LIMIT 1 FOR UPDATE SKIP LOCKED
                        )
                        UPDATE contextflow.ai_jobs j
                        SET status = 'PROCESSING', worker_token = ?,
                            lease_expires_at = now() + interval '120 seconds',
                            attempt_number = attempt_number + 1, updated_at = now()
                        FROM next WHERE j.id = next.id
                        RETURNING j.*
                        """,
                        this::mapJob,
                        CLEANUP_JOB_TYPE,
                        UUID.randomUUID())
                .stream()
                .findFirst();
    }

    public Optional<GenerationJob> claimNextCondensationJob() {
        List<UUID> expiredJobIds =
                jdbc.queryForList(
                        """
                        UPDATE contextflow.ai_jobs
                        SET status = 'FAILED', error_code = 'WORKER_LEASE_EXPIRED',
                            worker_token = NULL, lease_expires_at = NULL, finished_at = now(), updated_at = now()
                        WHERE job_type = ? AND status = 'PROCESSING' AND lease_expires_at <= now()
                        RETURNING id
                        """,
                        UUID.class,
                        CONDENSATION_JOB_TYPE);
        if (!expiredJobIds.isEmpty()) {
            jdbc.update(
                    """
                    UPDATE contextflow.deletion_stage_items
                    SET stage_status = 'FAILED', updated_at = now()
                    WHERE condensation_job_id = ANY(?) AND stage_status = 'PROCESSING'
                    """,
                    (Object) expiredJobIds.toArray(UUID[]::new));
        }

        Optional<GenerationJob> claimed =
                jdbc
                        .query(
                                """
                                WITH next AS (
                                    SELECT id FROM contextflow.ai_jobs
                                    WHERE job_type = ? AND status = 'PENDING'
                                    ORDER BY created_at, coalesce((result_payload->>'stageOrder')::int, 0), id
                                    LIMIT 1 FOR UPDATE SKIP LOCKED
                                )
                                UPDATE contextflow.ai_jobs j
                                SET status = 'PROCESSING', worker_token = ?,
                                    lease_expires_at = now() + interval '120 seconds',
                                    attempt_number = attempt_number + 1, updated_at = now()
                                FROM next WHERE j.id = next.id
                                RETURNING j.*
                                """,
                                this::mapJob,
                                CONDENSATION_JOB_TYPE,
                                UUID.randomUUID())
                        .stream()
                        .findFirst();
        claimed.ifPresent(job ->
                jdbc.update(
                        """
                        UPDATE contextflow.deletion_stage_items
                        SET stage_status = 'PROCESSING', updated_at = now()
                        WHERE project_id = ? AND condensation_job_id = ? AND stage_status = 'PENDING'
                        """,
                        job.getProjectId(),
                        job.getId()));
        return claimed;
    }

    public Optional<GenerationJob> findJob(UUID projectId, UUID jobId, boolean lock) {
        return jdbc
                .query(
                        "SELECT * FROM contextflow.ai_jobs WHERE project_id = ? AND id = ?"
                                + (lock ? " FOR UPDATE" : ""),
                        this::mapJob,
                        projectId,
                        jobId)
                .stream()
                .findFirst();
    }

    public Map<UUID, JobPayloadRow> findPayloadsByIds(UUID projectId, List<UUID> jobIds) {
        Map<UUID, JobPayloadRow> result = new HashMap<>();
        if (jobIds.isEmpty()) {
            return result;
        }
        jdbc.query(
                """
                SELECT id, result_payload, error_code
                FROM contextflow.ai_jobs
                WHERE project_id = ? AND id = ANY(?)
                """,
                rs -> {
                    UUID id = rs.getObject("id", UUID.class);
                    ObjectNode node = parseObject(rs.getString("result_payload"));
                    result.put(
                            id,
                            JobPayloadRow.builder()
                                    .id(id)
                                    .payload(node)
                                    .errorCode(rs.getString("error_code"))
                                    .build());
                },
                projectId,
                (Object) jobIds.toArray(UUID[]::new));
        return result;
    }

    public void finishJob(
            UUID projectId, UUID jobId, ObjectNode payload, String status, String errorCode) {
        jdbc.update(
                """
                UPDATE contextflow.ai_jobs
                SET status = ?, error_code = ?,
                    result_payload = coalesce(CAST(? AS jsonb), result_payload),
                    worker_token = NULL, lease_expires_at = NULL,
                    finished_at = CASE WHEN ? IN ('COMPLETED','FAILED','CANCELLED') THEN now() ELSE NULL END,
                    updated_at = now()
                WHERE project_id = ? AND id = ?
                """,
                status,
                errorCode,
                payload == null ? null : payload.toString(),
                status,
                projectId,
                jobId);
    }

    public void updateJobPayload(UUID projectId, UUID jobId, ObjectNode payload) {
        jdbc.update(
                """
                UPDATE contextflow.ai_jobs
                SET result_payload = CAST(? AS jsonb), updated_at = now()
                WHERE project_id = ? AND id = ?
                """,
                payload.toString(),
                projectId,
                jobId);
    }

    public void cancelNonTerminalJob(UUID projectId, UUID jobId) {
        if (jobId == null) {
            return;
        }
        jdbc.update(
                """
                UPDATE contextflow.ai_jobs
                SET status = 'CANCELLED', worker_token = NULL, lease_expires_at = NULL,
                    finished_at = now(), updated_at = now()
                WHERE project_id = ? AND id = ? AND status IN ('PENDING', 'PROCESSING', 'REVIEW_REQUIRED')
                """,
                projectId,
                jobId);
    }

    public void storeProviderSteps(
            UUID projectId, UUID jobId, UUID stageId, String nativeStepsJson) {
        jdbc.update(
                """
                INSERT INTO contextflow.ai_job_provider_steps (
                    id, project_id, job_id, source_scope_type, source_scope_id, native_output_steps
                ) VALUES (?, ?, ?, 'MAIN_STAGE', ?, CAST(? AS json))
                """,
                UUID.randomUUID(),
                projectId,
                jobId,
                stageId,
                nativeStepsJson);
    }

    private GenerationJob mapJob(ResultSet rs, int idx) throws SQLException {
        return GenerationJob.builder()
                .id(rs.getObject("id", UUID.class))
                .projectId(rs.getObject("project_id", UUID.class))
                .userId(rs.getObject("initiated_by_user_id", UUID.class))
                .targetId(rs.getObject("target_scope_id", UUID.class))
                .correlationId(rs.getObject("correlation_id", UUID.class))
                .workerToken(rs.getObject("worker_token", UUID.class))
                .task(parseTask(rs.getString("job_type")))
                .fingerprint(rs.getBytes("source_fingerprint"))
                .payload(parseObject(rs.getString("result_payload")))
                .status(rs.getString("status"))
                .errorCode(rs.getString("error_code"))
                .build();
    }

    private static GenerationTask parseTask(String raw) {
        try {
            return GenerationTask.valueOf(raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private ObjectNode parseObject(String raw) {
        if (raw == null || raw.isBlank()) {
            return mapper.createObjectNode();
        }
        try {
            return mapper.readTree(raw) instanceof ObjectNode obj ? obj : mapper.createObjectNode();
        } catch (JsonProcessingException ex) {
            return mapper.createObjectNode();
        }
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JobPayloadRow {
        private UUID id;
        private ObjectNode payload;
        private String errorCode;
    }
}
