package com.contextflow.ai.usage;

import java.sql.Timestamp;
import java.time.Instant;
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
public class ExecutionAuditRepository {
    private final JdbcTemplate jdbcTemplate;

    public void insertAudit(AuditWrite audit) {
        jdbcTemplate.update(
                """
                INSERT INTO contextflow.ai_execution_audits (
                    id, correlation_id, provider_call_id, contextflow_user_id, contextflow_project_id,
                    source_conversation_id, source_turn_id, job_id, prompt_envelope_version,
                    adapter_version, effective_privacy_tier, intent_context, evidence_sufficiency,
                    retrieval_status, estimated_input_tokens, pruning_applied,
                    selected_source_ids, latency_ms, execution_status, normalized_error_code,
                    created_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), ?, ?, ?, ?, CAST(? AS jsonb), ?, ?, ?, ?)
                """,
                UUID.randomUUID(),
                audit.getCorrelationId(),
                audit.getProviderCallId(),
                audit.getUserId(),
                audit.getProjectId(),
                audit.getConversationId(),
                audit.getTurnId(),
                audit.getJobId(),
                audit.getPromptEnvelopeVersion(),
                audit.getAdapterVersion(),
                audit.getEffectivePrivacyTier(),
                audit.getIntentContextJson(),
                audit.getEvidenceSufficiency(),
                audit.getRetrievalStatus(),
                audit.getEstimatedInputTokens(),
                audit.isPruningApplied(),
                audit.getSelectedSourceIdsJson(),
                audit.getLatencyMs(),
                audit.getExecutionStatus(),
                audit.getNormalizedErrorCode(),
                Timestamp.from(audit.getCreatedAt()));
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuditWrite {
        private UUID correlationId;
        private UUID providerCallId;
        private UUID userId;
        private UUID projectId;
        private UUID conversationId;
        private UUID turnId;
        private UUID jobId;
        private String promptEnvelopeVersion;
        private String adapterVersion;
        private String effectivePrivacyTier;
        private String intentContextJson;
        private String evidenceSufficiency;
        private String retrievalStatus;
        private Integer estimatedInputTokens;
        private boolean pruningApplied;
        private String selectedSourceIdsJson;
        private Integer latencyMs;
        private String executionStatus;
        private String normalizedErrorCode;
        private Instant createdAt;
    }
}
