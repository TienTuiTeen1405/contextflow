package com.contextflow.ai.usage;

import com.contextflow.ai.client.InternalStreamOutcome;
import com.contextflow.ai.client.InternalStreamPayloads.InternalUsagePayload;
import com.contextflow.ai.repository.ClaimedChatRequest;
import com.contextflow.ai.service.TaskModelConfig;
import com.contextflow.ai.usage.ExecutionAuditRepository.AuditWrite;
import com.contextflow.ai.usage.UsageRecordRepository.UsageRecordWrite;
import com.contextflow.common.config.AiServiceProperties;
import com.contextflow.context.dto.CompiledContextResult;
import com.contextflow.credential.service.DecryptedCredentialSnapshot;
import com.contextflow.knowledge.dto.EmbeddingUsageDto;
import com.contextflow.knowledge.port.EmbeddingCredentialProvider;
import com.contextflow.knowledge.port.EmbeddingCredentialSnapshot;
import com.contextflow.knowledge.port.EmbeddingUsageRecordRequest;
import com.contextflow.knowledge.port.EmbeddingUsageRecorder;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class UsageTrackingService implements EmbeddingUsageRecorder {
    private static final String PROMPT_ENVELOPE_VERSION = "v6.1";
    private static final String ADAPTER_VERSION = "ai-service/v1";

    private final UsageRecordRepository usageRepository;
    private final ExecutionAuditRepository auditRepository;
    private final AiServiceProperties aiServiceProperties;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public void recordChatDispatched(
            ClaimedChatRequest req,
            UUID providerCallId,
            TaskModelConfig modelConfig,
            DecryptedCredentialSnapshot credential,
            Instant occurredAt,
            String providerRequestId) {
        Instant safeOccurred = nonNullTruncated(occurredAt);
        usageRepository.recordInProgressDispatch(
                UsageRecordWrite.builder()
                        .providerCallId(providerCallId)
                        .correlationId(req.getCorrelationId())
                        .userId(req.getUserId())
                        .projectId(req.getProjectId())
                        .conversationId(req.getConversationId())
                        .taskType(modelConfig.getTaskType())
                        .provider(resolveProvider(modelConfig))
                        .apiInterface(modelConfig.getApiInterface())
                        .model(modelConfig.getPrimaryModel())
                        .providerRequestId(providerRequestId)
                        .credentialId(credential.getCredentialId())
                        .credentialVersion(credential.getCredentialVersion())
                        .ownerScope(credential.getOwnerScope())
                        .credentialTier(
                                credential.getDeclaredTier() != null
                                        ? credential.getDeclaredTier().name()
                                        : "UNKNOWN")
                        .googleCloudProjectRef(credential.getGoogleCloudProjectRef())
                        .attemptNumber(1)
                        .occurredAt(safeOccurred)
                        .executionStatus("IN_PROGRESS")
                        .usageStatus("UNAVAILABLE")
                        .usageJson("{}")
                        .build());
    }

    public void finalizeChatCall(
            ClaimedChatRequest req,
            UUID providerCallId,
            UUID committedTurnId,
            TaskModelConfig modelConfig,
            DecryptedCredentialSnapshot credential,
            InternalStreamOutcome outcome,
            String executionStatus,
            String errorCode) {
        boolean shouldRecord =
                outcome != null && (outcome.isDispatched() || outcome.isDispatchUncertain());
        if (!shouldRecord) {
            return;
        }
        Instant occurred = nonNullTruncated(outcome.getOccurredAt());
        Instant completed = nonNullTruncated(outcome.getCompletedAt());
        InternalUsagePayload usage = outcome.getUsage();
        long inTokens =
                usage != null && usage.getInputTokens() != null ? usage.getInputTokens() : 0L;
        long outTokens =
                usage != null && usage.getOutputTokens() != null ? usage.getOutputTokens() : 0L;
        String usageStatus =
                outcome.isDispatchUncertain()
                        ? "UNAVAILABLE"
                        : normalizeUsageStatus(outcome.getUsageStatus());

        usageRepository.upsertFinalizedUsage(
                UsageRecordWrite.builder()
                        .providerCallId(providerCallId)
                        .correlationId(req.getCorrelationId())
                        .userId(req.getUserId())
                        .projectId(req.getProjectId())
                        .conversationId(req.getConversationId())
                        .turnId(committedTurnId)
                        .taskType(modelConfig.getTaskType())
                        .provider(resolveProvider(modelConfig))
                        .apiInterface(modelConfig.getApiInterface())
                        .model(modelConfig.getPrimaryModel())
                        .providerRequestId(outcome.getProviderRequestId())
                        .credentialId(credential.getCredentialId())
                        .credentialVersion(credential.getCredentialVersion())
                        .ownerScope(credential.getOwnerScope())
                        .credentialTier(
                                credential.getDeclaredTier() != null
                                        ? credential.getDeclaredTier().name()
                                        : "UNKNOWN")
                        .googleCloudProjectRef(credential.getGoogleCloudProjectRef())
                        .attemptNumber(1)
                        .occurredAt(occurred)
                        .completedAt(completed)
                        .inputTokens(inTokens)
                        .outputTokens(outTokens)
                        .executionStatus(executionStatus)
                        .errorCode(errorCode)
                        .usageStatus(usageStatus)
                        .usageJson(serializeChatUsage(usage))
                        .build());
    }

    public void recordChatAudit(
            ClaimedChatRequest req,
            UUID providerCallIdOrNull,
            UUID committedTurnIdOrNull,
            CompiledContextResult compiled,
            String effectivePrivacyTier,
            int latencyMs,
            String executionStatus,
            String normalizedErrorCode) {
        try {
            String intentJson =
                    writeJson(
                            compiled.getPromptEnvelope()
                                    .getResponseInstructions()
                                    .getIntentContext());
            auditRepository.insertAudit(
                    AuditWrite.builder()
                            .correlationId(req.getCorrelationId())
                            .providerCallId(providerCallIdOrNull)
                            .userId(req.getUserId())
                            .projectId(req.getProjectId())
                            .conversationId(req.getConversationId())
                            .turnId(committedTurnIdOrNull)
                            .promptEnvelopeVersion(PROMPT_ENVELOPE_VERSION)
                            .adapterVersion(ADAPTER_VERSION)
                            .effectivePrivacyTier(effectivePrivacyTier)
                            .intentContextJson(intentJson)
                            .evidenceSufficiency(
                                    compiled.getPromptEnvelope()
                                            .getResponseInstructions()
                                            .getEvidenceSufficiency()
                                            .name())
                            .retrievalStatus(
                                    compiled.getPromptEnvelope()
                                            .getResponseInstructions()
                                            .getRetrievalStatus()
                                            .name())
                            .estimatedInputTokens(compiled.getEstimatedInputTokens())
                            .pruningApplied(compiled.isPruningApplied())
                            .selectedSourceIdsJson(buildSelectedSourceIdsJson(compiled))
                            .latencyMs(Math.max(0, latencyMs))
                            .executionStatus(executionStatus)
                            .normalizedErrorCode(normalizedErrorCode)
                            .createdAt(clock.instant().truncatedTo(ChronoUnit.MICROS))
                            .build());
        } catch (RuntimeException ex) {
            log.warn("Failed to persist ai_execution_audits for request {}", req.getId(), ex);
        }
    }

    @Override
    public void recordEmbeddingCall(EmbeddingUsageRecordRequest request) {
        if (request == null || request.getProviderCallId() == null) {
            return;
        }
        try {
            UUID userId = request.getUserId();
            if (userId == null && request.getProjectId() != null) {
                userId =
                        usageRepository.findProjectOwnerUserId(request.getProjectId()).orElse(null);
            }
            EmbeddingCredentialSnapshot cred = request.getCredentialSnapshot();
            UUID credId =
                    cred != null && cred.getCredentialId() != null
                            ? cred.getCredentialId()
                            : EmbeddingCredentialProvider.FALLBACK_PLATFORM_CREDENTIAL_ID;
            long credVersion =
                    cred != null && cred.getCredentialVersion() > 0
                            ? cred.getCredentialVersion()
                            : 1L;
            String ownerScope =
                    cred != null && cred.getOwnerScope() != null
                            ? cred.getOwnerScope()
                            : "PLATFORM";
            String credTier =
                    cred != null && cred.getDeclaredTier() != null
                            ? cred.getDeclaredTier()
                            : "UNKNOWN";

            Instant occurred = nonNullTruncated(request.getOccurredAt());
            Instant completed = nonNullTruncated(request.getCompletedAt());
            EmbeddingUsageDto usage = request.getUsage();
            long inTokens =
                    usage != null && usage.getInputTokens() != null ? usage.getInputTokens() : 0L;
            long outTokens =
                    usage != null && usage.getOutputTokens() != null ? usage.getOutputTokens() : 0L;

            usageRepository.upsertFinalizedUsage(
                    UsageRecordWrite.builder()
                            .providerCallId(request.getProviderCallId())
                            .correlationId(
                                    request.getCorrelationId() != null
                                            ? request.getCorrelationId()
                                            : UUID.randomUUID())
                            .userId(userId)
                            .projectId(request.getProjectId())
                            .conversationId(request.getConversationId())
                            .chunkBatchId(request.getChunkBatchId())
                            .indexGenerationId(request.getIndexGenerationId())
                            .taskType(request.getTaskType())
                            .provider(aiServiceProperties.resolveProviderName())
                            .apiInterface("GEMINI_EMBEDDINGS")
                            .model(
                                    request.getModel() != null
                                            ? request.getModel()
                                            : "gemini-embedding-001")
                            .providerRequestId(request.getProviderRequestId())
                            .credentialId(credId)
                            .credentialVersion(credVersion)
                            .ownerScope(ownerScope)
                            .credentialTier(credTier)
                            .googleCloudProjectRef(
                                    cred != null ? cred.getGoogleCloudProjectRef() : null)
                            .attemptNumber(1)
                            .occurredAt(occurred)
                            .completedAt(completed)
                            .inputTokens(inTokens)
                            .outputTokens(outTokens)
                            .executionStatus(request.getExecutionStatus())
                            .errorCode(request.getErrorCode())
                            .usageStatus(normalizeUsageStatus(request.getUsageStatus()))
                            .usageJson(serializeEmbeddingUsage(usage))
                            .build());
        } catch (RuntimeException ex) {
            log.warn(
                    "Failed to record embedding usage for call {}",
                    request.getProviderCallId(),
                    ex);
        }
    }

    private String resolveProvider(TaskModelConfig config) {
        if (config.getProvider() != null && !config.getProvider().isBlank()) {
            return config.getProvider();
        }
        return aiServiceProperties.resolveProviderName();
    }

    private Instant nonNullTruncated(Instant instant) {
        return (instant != null ? instant : clock.instant()).truncatedTo(ChronoUnit.MICROS);
    }

    private static String normalizeUsageStatus(String raw) {
        if ("AVAILABLE".equals(raw) || "PARTIAL".equals(raw) || "UNAVAILABLE".equals(raw)) {
            return raw;
        }
        return "UNAVAILABLE";
    }

    private String serializeChatUsage(InternalUsagePayload usage) {
        if (usage == null) {
            return "{}";
        }
        return serializeUsageNumbers(
                usage.getInputTokens(),
                usage.getOutputTokens(),
                usage.getTotalTokens(),
                usage.getCachedTokens(),
                usage.getReasoningTokens());
    }

    private String serializeEmbeddingUsage(EmbeddingUsageDto usage) {
        if (usage == null) {
            return "{}";
        }
        return serializeUsageNumbers(
                usage.getInputTokens(),
                usage.getOutputTokens(),
                usage.getTotalTokens(),
                usage.getCachedTokens(),
                usage.getReasoningTokens());
    }

    private String serializeUsageNumbers(
            Long input, Long output, Long total, Long cached, Long reasoning) {
        ObjectNode node = objectMapper.createObjectNode();
        if (input != null) {
            node.put("inputTokens", input);
        }
        if (output != null) {
            node.put("outputTokens", output);
        }
        if (total != null) {
            node.put("totalTokens", total);
        }
        if (cached != null) {
            node.put("cachedTokens", cached);
        }
        if (reasoning != null) {
            node.put("reasoningTokens", reasoning);
        }
        return writeJson(node);
    }

    private String buildSelectedSourceIdsJson(CompiledContextResult compiled) {
        ObjectNode node = objectMapper.createObjectNode();
        putUuidArray(node, "activeWindowTurnIds", compiled.getActiveWindowTurnIds());
        putUuidArray(node, "historyTurnIds", compiled.getHistoryTurnIds());
        putUuidArray(node, "knowledgeItemIds", compiled.getKnowledgeItemIds());
        putUuidArray(node, "sotDecisionIds", compiled.getSotDecisionIds());
        return writeJson(node);
    }

    private static void putUuidArray(ObjectNode node, String field, List<UUID> ids) {
        ArrayNode arr = node.putArray(field);
        if (ids != null) {
            for (UUID id : ids) {
                arr.add(id.toString());
            }
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize usage/audit JSON.", ex);
        }
    }
}
