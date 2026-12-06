package com.contextflow.ai.usage;

import com.contextflow.ai.repository.GenerationJob;
import com.contextflow.credential.service.DecryptedCredentialSnapshot;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GenerationCallAccounting {
    private final UsageRecordRepository usage;
    private final ExecutionAuditRepository audits;

    @Transactional
    public void finish(
            GenerationJob job,
            UUID call,
            DecryptedCredentialSnapshot key,
            Instant start,
            JsonNode response,
            String error) {
        boolean dispatched =
                response.path("dispatched").asBoolean()
                        || response.path("dispatch_uncertain").asBoolean();
        Instant end = Instant.now();
        var payload = job.getPayload();
        UUID conversation = UUID.fromString(payload.path("conversationId").asText());
        String status = error == null ? "COMPLETED" : "FAILED";
        String tier = key.getDeclaredTier().name();
        if (dispatched) {
            var counts = response.path("usage");
            usage.upsertFinalizedUsage(
                    UsageRecordRepository.UsageRecordWrite.builder()
                            .providerCallId(call)
                            .correlationId(job.getCorrelationId())
                            .userId(job.getUserId())
                            .projectId(job.getProjectId())
                            .conversationId(conversation)
                            .jobId(job.getId())
                            .taskType(job.getTask().name())
                            .provider(payload.path("provider").asText())
                            .apiInterface(payload.path("apiInterface").asText())
                            .model(response.path("model").asText(payload.path("model").asText()))
                            .providerRequestId(response.path("provider_request_id").asText(null))
                            .credentialId(key.getCredentialId())
                            .credentialVersion(key.getCredentialVersion())
                            .ownerScope("PLATFORM")
                            .credentialTier(tier)
                            .googleCloudProjectRef(key.getGoogleCloudProjectRef())
                            .occurredAt(start)
                            .completedAt(end)
                            .executionStatus(status)
                            .errorCode(error)
                            .inputTokens(counts.path("input_tokens").asLong())
                            .outputTokens(counts.path("output_tokens").asLong())
                            .usageStatus(response.path("usage_status").asText("UNAVAILABLE"))
                            .usageJson(counts.isObject() ? counts.toString() : "{}")
                            .build());
        }
        audits.insertAudit(
                ExecutionAuditRepository.AuditWrite.builder()
                        .providerCallId(dispatched ? call : null)
                        .correlationId(job.getCorrelationId())
                        .userId(job.getUserId())
                        .projectId(job.getProjectId())
                        .conversationId(conversation)
                        .jobId(job.getId())
                        .promptEnvelopeVersion("v1")
                        .adapterVersion("v1")
                        .effectivePrivacyTier(dispatched ? tier : "NOT_DISPATCHED")
                        .selectedSourceIdsJson("{\"turnIds\":" + payload.path("turnIds") + "}")
                        .executionStatus(status)
                        .normalizedErrorCode(error)
                        .createdAt(end)
                        .build());
    }
}
