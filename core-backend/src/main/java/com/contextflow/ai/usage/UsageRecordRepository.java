package com.contextflow.ai.usage;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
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
import org.springframework.transaction.support.TransactionTemplate;

@Repository
@RequiredArgsConstructor
public class UsageRecordRepository {
    private static final DateTimeFormatter PERIOD_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM").withZone(ZoneOffset.UTC);

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;

    public Optional<UUID> findProjectOwnerUserId(UUID projectId) {
        if (projectId == null) {
            return Optional.empty();
        }
        return jdbcTemplate
                .query(
                        "SELECT owner_user_id FROM contextflow.projects WHERE id = ?",
                        (rs, idx) -> rs.getObject("owner_user_id", UUID.class),
                        projectId)
                .stream()
                .findFirst();
    }

    public void recordInProgressDispatch(UsageRecordWrite write) {
        transactionTemplate.executeWithoutResult(status -> {
            int inserted =
                    jdbcTemplate.update(
                            """
                            INSERT INTO contextflow.ai_usage_records (
                                provider_call_id, correlation_id, contextflow_user_id, contextflow_project_id,
                                source_conversation_id, source_turn_id, job_id,
                                source_knowledge_item_id, source_chunk_id, chunk_batch_id, index_generation_id,
                                task_type, provider, api_interface, model, provider_request_id,
                                credential_id, credential_version, owner_scope, credential_tier,
                                google_cloud_project_ref, attempt_number, occurred_at,
                                accounted_input_tokens, accounted_output_tokens, request_counted,
                                completed_at, execution_status, error_code, usage_status, usage
                            )
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, 0, true, NULL, 'IN_PROGRESS', NULL, 'UNAVAILABLE', '{}'::jsonb)
                            ON CONFLICT (provider_call_id) DO NOTHING
                            """,
                            write.getProviderCallId(),
                            write.getCorrelationId(),
                            write.getUserId(),
                            write.getProjectId(),
                            write.getConversationId(),
                            write.getTurnId(),
                            write.getJobId(),
                            write.getKnowledgeItemId(),
                            write.getChunkId(),
                            write.getChunkBatchId(),
                            write.getIndexGenerationId(),
                            write.getTaskType(),
                            write.getProvider(),
                            write.getApiInterface(),
                            write.getModel(),
                            write.getProviderRequestId(),
                            write.getCredentialId(),
                            write.getCredentialVersion(),
                            write.getOwnerScope(),
                            write.getCredentialTier(),
                            write.getGoogleCloudProjectRef(),
                            Math.max(1, write.getAttemptNumber()),
                            Timestamp.from(write.getOccurredAt()));
            if (inserted > 0 && write.getUserId() != null) {
                addToCounter(
                        write.getUserId(),
                        PERIOD_FMT.format(write.getOccurredAt()),
                        0L,
                        0L,
                        1L,
                        write.getOccurredAt());
            }
        });
    }

    public void upsertFinalizedUsage(UsageRecordWrite write) {
        transactionTemplate.executeWithoutResult(status -> {
            long inTokens = Math.max(0L, write.getInputTokens());
            long outTokens = Math.max(0L, write.getOutputTokens());

            List<LockedCounterState> existing =
                    jdbcTemplate.query(
                            """
                            SELECT occurred_at, accounted_input_tokens, accounted_output_tokens, request_counted
                            FROM contextflow.ai_usage_records
                            WHERE provider_call_id = ?
                            FOR UPDATE
                            """,
                            (rs, idx) ->
                                    new LockedCounterState(
                                            rs.getTimestamp("occurred_at").toInstant(),
                                            rs.getLong("accounted_input_tokens"),
                                            rs.getLong("accounted_output_tokens"),
                                            rs.getBoolean("request_counted")),
                            write.getProviderCallId());

            Instant effectiveOccurredAt =
                    existing.isEmpty() ? write.getOccurredAt() : existing.getFirst().occurredAt;
            Instant rawCompleted =
                    write.getCompletedAt() != null ? write.getCompletedAt() : effectiveOccurredAt;
            Instant safeCompleted =
                    rawCompleted.isBefore(effectiveOccurredAt) ? effectiveOccurredAt : rawCompleted;

            if (existing.isEmpty()) {
                jdbcTemplate.update(
                        """
                        INSERT INTO contextflow.ai_usage_records (
                            provider_call_id, correlation_id, contextflow_user_id, contextflow_project_id,
                            source_conversation_id, source_turn_id, job_id,
                            source_knowledge_item_id, source_chunk_id, chunk_batch_id, index_generation_id,
                            task_type, provider, api_interface, model, provider_request_id,
                            credential_id, credential_version, owner_scope, credential_tier,
                            google_cloud_project_ref, attempt_number, occurred_at,
                            accounted_input_tokens, accounted_output_tokens, request_counted,
                            completed_at, execution_status, error_code, usage_status, usage
                        )
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, true, ?, ?, ?, ?, CAST(? AS jsonb))
                        """,
                        write.getProviderCallId(),
                        write.getCorrelationId(),
                        write.getUserId(),
                        write.getProjectId(),
                        write.getConversationId(),
                        write.getTurnId(),
                        write.getJobId(),
                        write.getKnowledgeItemId(),
                        write.getChunkId(),
                        write.getChunkBatchId(),
                        write.getIndexGenerationId(),
                        write.getTaskType(),
                        write.getProvider(),
                        write.getApiInterface(),
                        write.getModel(),
                        write.getProviderRequestId(),
                        write.getCredentialId(),
                        write.getCredentialVersion(),
                        write.getOwnerScope(),
                        write.getCredentialTier(),
                        write.getGoogleCloudProjectRef(),
                        Math.max(1, write.getAttemptNumber()),
                        Timestamp.from(effectiveOccurredAt),
                        inTokens,
                        outTokens,
                        Timestamp.from(safeCompleted),
                        write.getExecutionStatus(),
                        write.getErrorCode(),
                        write.getUsageStatus(),
                        write.getUsageJson());
                if (write.getUserId() != null) {
                    addToCounter(
                            write.getUserId(),
                            PERIOD_FMT.format(effectiveOccurredAt),
                            inTokens,
                            outTokens,
                            1L,
                            safeCompleted);
                }
            } else {
                LockedCounterState prev = existing.getFirst();
                long newIn = Math.max(prev.accountedInputTokens, inTokens);
                long newOut = Math.max(prev.accountedOutputTokens, outTokens);
                long deltaIn = newIn - prev.accountedInputTokens;
                long deltaOut = newOut - prev.accountedOutputTokens;
                long deltaReqs = prev.requestCounted ? 0L : 1L;

                jdbcTemplate.update(
                        """
                        UPDATE contextflow.ai_usage_records
                        SET source_turn_id = COALESCE(?, source_turn_id),
                            provider_request_id = COALESCE(?, provider_request_id),
                            accounted_input_tokens = ?,
                            accounted_output_tokens = ?,
                            request_counted = true,
                            completed_at = ?,
                            execution_status = ?,
                            error_code = ?,
                            usage_status = ?,
                            usage = CAST(? AS jsonb)
                        WHERE provider_call_id = ?
                        """,
                        write.getTurnId(),
                        write.getProviderRequestId(),
                        newIn,
                        newOut,
                        Timestamp.from(safeCompleted),
                        write.getExecutionStatus(),
                        write.getErrorCode(),
                        write.getUsageStatus(),
                        write.getUsageJson(),
                        write.getProviderCallId());
                if (write.getUserId() != null
                        && (deltaIn > 0L || deltaOut > 0L || deltaReqs > 0L)) {
                    addToCounter(
                            write.getUserId(),
                            PERIOD_FMT.format(effectiveOccurredAt),
                            deltaIn,
                            deltaOut,
                            deltaReqs,
                            safeCompleted);
                }
            }
        });
    }

    private void addToCounter(
            UUID userId,
            String periodKey,
            long deltaInput,
            long deltaOutput,
            long deltaRequests,
            Instant updatedAt) {
        jdbcTemplate.update(
                """
                INSERT INTO contextflow.user_usage_counters (
                    user_id, period_key, total_input_tokens, total_output_tokens,
                    total_requests, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (user_id, period_key) DO UPDATE
                SET total_input_tokens = user_usage_counters.total_input_tokens + EXCLUDED.total_input_tokens,
                    total_output_tokens = user_usage_counters.total_output_tokens + EXCLUDED.total_output_tokens,
                    total_requests = user_usage_counters.total_requests + EXCLUDED.total_requests,
                    updated_at = EXCLUDED.updated_at
                """,
                userId,
                periodKey,
                deltaInput,
                deltaOutput,
                deltaRequests,
                Timestamp.from(updatedAt));
    }

    @AllArgsConstructor
    private static final class LockedCounterState {
        private final Instant occurredAt;
        private final long accountedInputTokens;
        private final long accountedOutputTokens;
        private final boolean requestCounted;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UsageRecordWrite {
        private UUID providerCallId;
        private UUID correlationId;
        private UUID userId;
        private UUID projectId;
        private UUID conversationId;
        private UUID turnId;
        private UUID jobId;
        private UUID knowledgeItemId;
        private UUID chunkId;
        private UUID chunkBatchId;
        private UUID indexGenerationId;
        private String taskType;
        private String provider;
        private String apiInterface;
        private String model;
        private String providerRequestId;
        private UUID credentialId;
        private long credentialVersion;
        private String ownerScope;
        private String credentialTier;
        private String googleCloudProjectRef;
        @Builder.Default private int attemptNumber = 1;
        private Instant occurredAt;
        private Instant completedAt;
        private long inputTokens;
        private long outputTokens;
        private String executionStatus;
        private String errorCode;
        private String usageStatus;
        @Builder.Default private String usageJson = "{}";
    }
}
