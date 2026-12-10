package com.contextflow.admin.jobs.repository;

import com.contextflow.admin.jobs.dto.AdminAiJobResponse;
import com.contextflow.admin.jobs.dto.AdminAiJobsPageResponse;
import com.contextflow.admin.jobs.dto.AdminEmbeddingOutboxPageResponse;
import com.contextflow.admin.jobs.dto.AdminEmbeddingOutboxResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AdminMonitoringRepository {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public AdminAiJobsPageResponse listAiJobs(
            int page, int size, String status, String jobType, UUID projectId) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1 ");
        List<Object> args = new ArrayList<>();
        if (status != null) {
            where.append(" AND status = ? ");
            args.add(status);
        }
        if (jobType != null) {
            where.append(" AND job_type = ? ");
            args.add(jobType);
        }
        if (projectId != null) {
            where.append(" AND project_id = ? ");
            args.add(projectId);
        }

        Long totalObj =
                jdbcTemplate.queryForObject(
                        "SELECT count(*) FROM contextflow.ai_jobs" + where,
                        Long.class,
                        args.toArray());
        long total = totalObj == null ? 0L : totalObj;

        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((long) page * size);

        List<AdminAiJobResponse> items =
                jdbcTemplate.query(
                        """
                        SELECT id, project_id, initiated_by_user_id, correlation_id,
                               job_type, target_scope_type, target_scope_id, status,
                               result_payload::text AS result_payload, attempt_number,
                               error_code, created_at, updated_at, finished_at
                        FROM contextflow.ai_jobs
                        """
                                + where
                                + """
                                ORDER BY created_at DESC, id DESC
                                LIMIT ? OFFSET ?
                                """,
                        this::mapAiJob,
                        pageArgs.toArray());

        return new AdminAiJobsPageResponse(items, page, size, total);
    }

    public AdminEmbeddingOutboxPageResponse listEmbeddingOutbox(
            int page, int size, String status, UUID projectId) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1 ");
        List<Object> args = new ArrayList<>();
        if (status != null) {
            where.append(" AND status = ? ");
            args.add(status);
        }
        if (projectId != null) {
            where.append(" AND project_id = ? ");
            args.add(projectId);
        }

        Long totalObj =
                jdbcTemplate.queryForObject(
                        "SELECT count(*) FROM contextflow.embedding_outbox" + where,
                        Long.class,
                        args.toArray());
        long total = totalObj == null ? 0L : totalObj;

        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((long) page * size);

        List<AdminEmbeddingOutboxResponse> items =
                jdbcTemplate.query(
                        """
                        SELECT id, project_id, knowledge_item_id, chunk_id, index_generation_id,
                               source_revision, status, error_category, estimated_tokens,
                               attempt_count, next_retry_at, last_error_code, created_at, updated_at
                        FROM contextflow.embedding_outbox
                        """
                                + where
                                + """
                                ORDER BY updated_at DESC, id DESC
                                LIMIT ? OFFSET ?
                                """,
                        this::mapOutbox,
                        pageArgs.toArray());

        return new AdminEmbeddingOutboxPageResponse(items, page, size, total);
    }

    public int resumeBlockedOutbox(UUID projectId, List<String> statuses) {
        String placeholders =
                statuses.stream().map(ignored -> "?").collect(Collectors.joining(", "));
        StringBuilder sql =
                new StringBuilder(
                                """
                                UPDATE contextflow.embedding_outbox
                                SET status = 'PENDING',
                                    error_category = NULL,
                                    last_error_code = NULL,
                                    next_retry_at = now(),
                                    worker_token = NULL,
                                    lease_expires_at = NULL,
                                    updated_at = now()
                                WHERE status IN (
                                """)
                        .append(placeholders)
                        .append(")");
        List<Object> args = new ArrayList<>(statuses);
        if (projectId != null) {
            sql.append(" AND project_id = ?");
            args.add(projectId);
        }
        return jdbcTemplate.update(sql.toString(), args.toArray());
    }

    private AdminAiJobResponse mapAiJob(ResultSet rs, int rowNum) throws SQLException {
        Timestamp finished = rs.getTimestamp("finished_at");
        return AdminAiJobResponse.builder()
                .id(rs.getObject("id", UUID.class))
                .projectId(rs.getObject("project_id", UUID.class))
                .initiatedByUserId(rs.getObject("initiated_by_user_id", UUID.class))
                .correlationId(rs.getObject("correlation_id", UUID.class))
                .jobType(rs.getString("job_type"))
                .targetScopeType(rs.getString("target_scope_type"))
                .targetScopeId(rs.getObject("target_scope_id", UUID.class))
                .status(rs.getString("status"))
                .resultPayload(parseJson(rs.getString("result_payload")))
                .attemptNumber(rs.getInt("attempt_number"))
                .errorCode(rs.getString("error_code"))
                .createdAt(rs.getTimestamp("created_at").toInstant())
                .updatedAt(rs.getTimestamp("updated_at").toInstant())
                .finishedAt(finished == null ? null : finished.toInstant())
                .build();
    }

    private AdminEmbeddingOutboxResponse mapOutbox(ResultSet rs, int rowNum) throws SQLException {
        return AdminEmbeddingOutboxResponse.builder()
                .id(rs.getObject("id", UUID.class))
                .projectId(rs.getObject("project_id", UUID.class))
                .knowledgeItemId(rs.getObject("knowledge_item_id", UUID.class))
                .chunkId(rs.getObject("chunk_id", UUID.class))
                .indexGenerationId(rs.getObject("index_generation_id", UUID.class))
                .sourceRevision(rs.getLong("source_revision"))
                .status(rs.getString("status"))
                .errorCategory(rs.getString("error_category"))
                .estimatedTokens(rs.getInt("estimated_tokens"))
                .attemptCount(rs.getInt("attempt_count"))
                .nextRetryAt(rs.getTimestamp("next_retry_at").toInstant())
                .lastErrorCode(rs.getString("last_error_code"))
                .createdAt(rs.getTimestamp("created_at").toInstant())
                .updatedAt(rs.getTimestamp("updated_at").toInstant())
                .build();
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
}
