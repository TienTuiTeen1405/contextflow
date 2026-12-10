package com.contextflow.ai.service;

import com.contextflow.ai.client.AiStreamClient;
import com.contextflow.ai.client.AiStreamClient.AiStreamListener;
import com.contextflow.ai.client.InternalStreamInput;
import com.contextflow.ai.client.InternalStreamInput.StreamOptions;
import com.contextflow.ai.client.InternalStreamOutcome;
import com.contextflow.ai.client.InternalStreamPayloads.InternalUsagePayload;
import com.contextflow.ai.client.InternalStreamPayloads.ProviderDispatchedPayload;
import com.contextflow.ai.config.ChatWorkerProperties;
import com.contextflow.ai.dto.ContentBlockInput;
import com.contextflow.ai.repository.AiRequestEventRepository;
import com.contextflow.ai.repository.ChatWorkerRepository;
import com.contextflow.ai.repository.ChatWorkerRepository.CommitResult;
import com.contextflow.ai.repository.ClaimedChatRequest;
import com.contextflow.ai.service.ChatPrecheckResult.ResolvedQuoteData;
import com.contextflow.ai.usage.UsageTrackingService;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.context.dto.CompiledContextResult;
import com.contextflow.context.dto.ContentBlockDto;
import com.contextflow.context.dto.ContextCompileRequest;
import com.contextflow.context.dto.DegradedComponentDto;
import com.contextflow.context.dto.IntentContextDto;
import com.contextflow.context.dto.PrivacyTier;
import com.contextflow.context.service.ContextCompilerService;
import com.contextflow.credential.dto.DeclaredTier;
import com.contextflow.credential.service.CredentialDispatchService;
import com.contextflow.credential.service.DecryptedCredentialSnapshot;
import com.contextflow.identity.UserIdentity;
import com.contextflow.knowledge.dto.TurnContentBlockDto;
import com.contextflow.knowledge.dto.TurnIngestionRequest;
import com.contextflow.knowledge.dto.TurnQuoteExclusionDto;
import com.contextflow.knowledge.port.EmbeddingUsageContext;
import com.contextflow.knowledge.service.KnowledgeIngestionService;
import com.contextflow.sot.service.SotAutoDistillationService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class ChatBackgroundWorker {
    private static final String SOT_NOT_CONFIGURED_REASON = "SOT_NOT_CONFIGURED";

    private final ChatWorkerProperties properties;
    private final ChatWorkerRepository workerRepository;
    private final AiRequestEventRepository eventRepository;
    private final ContextCompilerService contextCompilerService;
    private final ContinuityEpochService epochService;
    private final CredentialDispatchService credentialDispatchService;
    private final AiStreamClient aiStreamClient;
    private final KnowledgeIngestionService knowledgeIngestionService;
    private final SotAutoDistillationService sotAutoDistillationService;
    private final UsageTrackingService usageTrackingService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    private final ScheduledExecutorService maintenanceScheduler =
            Executors.newScheduledThreadPool(2);

    @PreDestroy
    public void shutdownScheduler() {
        maintenanceScheduler.shutdownNow();
    }

    public boolean processNextAccepted() {
        Optional<ClaimedChatRequest> claimed =
                workerRepository.claimNextAccepted(
                        clock.instant(), Duration.ofSeconds(properties.getLeaseSeconds()));
        if (claimed.isEmpty()) {
            return false;
        }
        executeClaimed(claimed.get());
        return true;
    }

    public boolean processSpecificAccepted(UUID requestId) {
        Optional<ClaimedChatRequest> claimed =
                workerRepository.claimSpecificAccepted(
                        requestId,
                        clock.instant(),
                        Duration.ofSeconds(properties.getLeaseSeconds()));
        if (claimed.isEmpty()) {
            return false;
        }
        executeClaimed(claimed.get());
        return true;
    }

    public int reclaimExpiredLeases() {
        return workerRepository.reclaimExpiredLeases(clock.instant());
    }

    private void executeClaimed(ClaimedChatRequest req) {
        String prevCorrelationId = MDC.get("correlationId");
        var prevAuth = SecurityContextHolder.getContext().getAuthentication();
        try {
            MDC.put("correlationId", req.getCorrelationId().toString());
            SecurityContextHolder.getContext()
                    .setAuthentication(
                            new UsernamePasswordAuthenticationToken(
                                    (UserIdentity) req::getUserId, null, List.of()));
            runInsideContext(req);
        } catch (ApiProblem problem) {
            failRequest(
                    req,
                    problem.code(),
                    safeMessageForProblem(problem.code()),
                    problem.code().retryable(),
                    null);
        } catch (RuntimeException ex) {
            log.warn("Unexpected error processing chat request {}", req.getId(), ex);
            failRequest(
                    req,
                    ErrorCode.PROVIDER_UNAVAILABLE,
                    "Hệ thống xử lý AI gặp sự cố tạm thời. Vui lòng thử lại.",
                    true,
                    null);
        } finally {
            SecurityContextHolder.clearContext();
            if (prevAuth != null) {
                SecurityContextHolder.getContext().setAuthentication(prevAuth);
            }
            if (prevCorrelationId != null) {
                MDC.put("correlationId", prevCorrelationId);
            } else {
                MDC.remove("correlationId");
            }
        }
    }

    private void runInsideContext(ClaimedChatRequest req) {
        long startMs = clock.millis();
        QueuedChatInput queued = req.getQueuedInput();
        ContextCompileRequest compileRequest =
                ContextCompileRequest.builder()
                        .projectId(req.getProjectId())
                        .conversationId(req.getConversationId())
                        .mainStageId(req.getMainStageId())
                        .subBranchId(req.getSubBranchId())
                        .currentUserContentBlocks(toCompileBlocks(queued.getUserContentBlocks()))
                        .explicitReferences(queued.getResolvedExplicitReferences())
                        .intentContext(new IntentContextDto())
                        .build();

        CompiledContextResult compiled;
        EmbeddingUsageContext.set(
                new EmbeddingUsageContext.Snapshot(
                        req.getCorrelationId(),
                        req.getUserId(),
                        req.getProjectId(),
                        req.getConversationId()));
        try {
            compiled = contextCompilerService.compile(compileRequest);
        } finally {
            EmbeddingUsageContext.clear();
        }
        if (!workerRepository.isStillInProgressWithToken(req.getId(), req.getWorkerToken())) {
            return;
        }

        List<DegradedComponentDto> realDegraded =
                filterRealDegradedComponents(
                        compiled.getPromptEnvelope()
                                .getResponseInstructions()
                                .getDegradedComponents());
        if (!realDegraded.isEmpty()) {
            String degradedJson =
                    serializeRetrievalDegraded(
                            req.getId(),
                            compiled.getPromptEnvelope()
                                    .getResponseInstructions()
                                    .getRetrievalStatus(),
                            realDegraded);
            if (eventRepository
                    .appendWhileInProgress(
                            req.getId(), req.getWorkerToken(), "retrieval.degraded", degradedJson)
                    .isEmpty()) {
                return;
            }
        }

        DeclaredTier effectivePrivacy =
                strictestPrivacy(
                        queued.getEffectivePrivacyTierPlanned(),
                        compiled.getEffectivePrivacyTier());
        String startedJson = serializeStarted(req.getId(), effectivePrivacy, queued, compiled);
        if (eventRepository
                .appendWhileInProgress(
                        req.getId(), req.getWorkerToken(), "assistant.started", startedJson)
                .isEmpty()) {
            return;
        }

        String taskType =
                req.getSubBranchId() == null
                        ? ContinuityEpochService.TASK_CHAT_MAIN
                        : ContinuityEpochService.TASK_CHAT_SUB_BRANCH;
        TaskModelConfig modelConfig = epochService.resolveChatModelConfig(taskType);
        DecryptedCredentialSnapshot userCredential =
                credentialDispatchService.decryptUserCredentialForDispatch(
                        req.getUserId(),
                        queued.getUserCredentialId(),
                        queued.getUserCredentialVersion());

        UUID providerCallId = UUID.randomUUID();
        InternalStreamInput streamInput =
                InternalStreamInput.builder()
                        .correlationId(req.getCorrelationId())
                        .providerCallId(providerCallId)
                        .taskType(taskType)
                        .providerOptions(
                                StreamOptions.builder()
                                        .model(modelConfig.getPrimaryModel())
                                        .apiInterface(modelConfig.getApiInterface())
                                        .store(false)
                                        .stream(true)
                                        .timeoutSeconds(properties.getStreamTimeoutSeconds())
                                        .maxOutputTokens(properties.getMaxOutputTokens())
                                        .build())
                        .prompt(compiled.getPromptEnvelope())
                        .build();

        DeltaCoalescer coalescer =
                new DeltaCoalescer(
                        properties.getDeltaMaxChars(),
                        properties.getDeltaMaxDelayMs(),
                        clock,
                        chunk -> emitDelta(req, chunk));

        ScheduledFuture<?> leaseTask =
                maintenanceScheduler.scheduleAtFixedRate(
                        () -> renewLeaseAndFlush(req, coalescer),
                        properties.getLeaseRenewSeconds(),
                        properties.getLeaseRenewSeconds(),
                        TimeUnit.SECONDS);
        ScheduledFuture<?> flushTask =
                maintenanceScheduler.scheduleAtFixedRate(
                        coalescer::flushIfDue,
                        Math.max(50L, properties.getDeltaMaxDelayMs()),
                        Math.max(50L, properties.getDeltaMaxDelayMs()),
                        TimeUnit.MILLISECONDS);

        InternalStreamOutcome outcome;
        try {
            outcome =
                    aiStreamClient.streamChat(
                            req.getId(),
                            streamInput,
                            userCredential.getApiKey(),
                            new AiStreamListener() {
                                @Override
                                public void onDispatched(ProviderDispatchedPayload event) {
                                    usageTrackingService.recordChatDispatched(
                                            req,
                                            providerCallId,
                                            modelConfig,
                                            userCredential,
                                            event.getOccurredAt(),
                                            event.getProviderRequestId());
                                }

                                @Override
                                public void onDelta(String text) {
                                    coalescer.accept(text);
                                }
                            });
        } finally {
            leaseTask.cancel(false);
            flushTask.cancel(false);
        }

        int latencyMs = (int) Math.max(0L, clock.millis() - startMs);
        boolean dispatchedOrUncertain = outcome.isDispatched() || outcome.isDispatchUncertain();
        String auditPrivacy = dispatchedOrUncertain ? effectivePrivacy.name() : "NOT_DISPATCHED";
        UUID auditProviderCallId = dispatchedOrUncertain ? providerCallId : null;

        if (outcome.isAborted()
                || !workerRepository.isStillInProgressWithToken(
                        req.getId(), req.getWorkerToken())) {
            usageTrackingService.finalizeChatCall(
                    req,
                    providerCallId,
                    null,
                    modelConfig,
                    userCredential,
                    outcome,
                    "CANCELLED",
                    null);
            usageTrackingService.recordChatAudit(
                    req,
                    auditProviderCallId,
                    null,
                    compiled,
                    auditPrivacy,
                    latencyMs,
                    "CANCELLED",
                    null);
            return;
        }
        if (!outcome.isCompleted()) {
            ChatErrorMapper.MappedChatError mapped = ChatErrorMapper.mapStreamFailure(outcome);
            failRequest(
                    req,
                    mapped.getErrorCode(),
                    mapped.getUserMessage(),
                    mapped.isRetryable(),
                    mapped.getRetryAfterSeconds());
            usageTrackingService.finalizeChatCall(
                    req,
                    providerCallId,
                    null,
                    modelConfig,
                    userCredential,
                    outcome,
                    "FAILED",
                    mapped.getErrorCode().name());
            usageTrackingService.recordChatAudit(
                    req,
                    auditProviderCallId,
                    null,
                    compiled,
                    auditPrivacy,
                    latencyMs,
                    "FAILED",
                    mapped.getErrorCode().name());
            return;
        }

        coalescer.flush();

        Instant finishedAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
        String resolvedUsageStatus =
                outcome.getUsageStatus() != null ? outcome.getUsageStatus() : "UNAVAILABLE";
        ObjectNode completedUsageNode = buildCompletedUsageNode(outcome.getUsage(), compiled);

        CommitResult committed =
                workerRepository.commitCompletedTurnAtomically(
                        req,
                        outcome.getAssistantText(),
                        outcome.getNativeOutputSteps(),
                        modelConfig.getPrimaryModel(),
                        outcome.getFinishReason(),
                        effectivePrivacy.name(),
                        resolvedUsageStatus,
                        completedUsageNode,
                        finishedAt);

        if (committed.isCommitted()) {
            UUID turnId = committed.getOutcome().getTurnId();
            usageTrackingService.finalizeChatCall(
                    req,
                    providerCallId,
                    turnId,
                    modelConfig,
                    userCredential,
                    outcome,
                    "COMPLETED",
                    null);
            usageTrackingService.recordChatAudit(
                    req,
                    auditProviderCallId,
                    turnId,
                    compiled,
                    auditPrivacy,
                    latencyMs,
                    "COMPLETED",
                    null);
            String userPlainText =
                    committed.getOutcome().getRewrittenBlocks().stream()
                            .filter(b -> "TEXT".equals(b.getType()))
                            .map(ContentBlockInput::getText)
                            .filter(t -> t != null && !t.isBlank())
                            .reduce((a, b) -> a + "\n" + b)
                            .orElse("");
            if (req.getSubBranchId() == null) {
                ingestCommittedMainTurnSafely(req, committed, outcome.getAssistantText());
                sotAutoDistillationService.distillMainTurnAsync(
                        req.getUserId(),
                        req.getProjectId(),
                        req.getMainStageId(),
                        turnId,
                        committed.getOutcome().getSequenceNo(),
                        committed.getOutcome().getSourceRevision(),
                        userPlainText,
                        outcome.getAssistantText());
            } else {
                sotAutoDistillationService.autoTitleSubBranchAsync(
                        req.getUserId(),
                        req.getProjectId(),
                        req.getConversationId(),
                        req.getSubBranchId(),
                        committed.getOutcome().getSequenceNo(),
                        userPlainText,
                        outcome.getAssistantText());
            }
        } else {
            String guardErr =
                    committed.getGuardErrorCode() != null
                            ? committed.getGuardErrorCode().name()
                            : null;
            String termStatus = guardErr != null ? "FAILED" : "CANCELLED";
            usageTrackingService.finalizeChatCall(
                    req,
                    providerCallId,
                    null,
                    modelConfig,
                    userCredential,
                    outcome,
                    termStatus,
                    guardErr);
            usageTrackingService.recordChatAudit(
                    req,
                    auditProviderCallId,
                    null,
                    compiled,
                    auditPrivacy,
                    latencyMs,
                    termStatus,
                    guardErr);
        }
    }

    private void renewLeaseAndFlush(ClaimedChatRequest req, DeltaCoalescer coalescer) {
        try {
            workerRepository.renewLease(
                    req.getId(),
                    req.getWorkerToken(),
                    clock.instant().plusSeconds(properties.getLeaseSeconds()));
            coalescer.flushIfDue();
        } catch (RuntimeException ex) {
            log.debug("Lease renewal tick failed for request {}", req.getId(), ex);
        }
    }

    private void emitDelta(ClaimedChatRequest req, String text) {
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("requestId", req.getId().toString());
        payload.put("text", text);
        eventRepository.appendWhileInProgress(
                req.getId(), req.getWorkerToken(), "assistant.delta", writeJson(payload));
    }

    private void failRequest(
            ClaimedChatRequest req,
            ErrorCode errorCode,
            String message,
            boolean retryable,
            Integer retryAfterSeconds) {
        workerRepository.markFailedWhileInProgress(
                req.getId(),
                req.getWorkerToken(),
                errorCode,
                message,
                retryable,
                retryAfterSeconds,
                clock.instant().truncatedTo(ChronoUnit.MICROS));
    }

    private void ingestCommittedMainTurnSafely(
            ClaimedChatRequest req, CommitResult result, String assistantText) {
        try {
            var outcome = result.getOutcome();
            List<TurnContentBlockDto> ingestionBlocks =
                    new ArrayList<>(outcome.getRewrittenBlocks().size());
            for (ContentBlockInput block : outcome.getRewrittenBlocks()) {
                if ("QUOTE_REF".equals(block.getType())) {
                    ingestionBlocks.add(TurnContentBlockDto.quoteRefBlock(block.getQuoteRefId()));
                } else {
                    ingestionBlocks.add(TurnContentBlockDto.textBlock(block.getText()));
                }
            }

            List<TurnQuoteExclusionDto> quoteSnapshots =
                    new ArrayList<>(req.getQueuedInput().getResolvedQuotes().size());
            for (ResolvedQuoteData q : req.getQueuedInput().getResolvedQuotes()) {
                UUID generatedId = outcome.getQuoteIdByClientRef().get(q.getQuoteRefId());
                if (generatedId != null) {
                    quoteSnapshots.add(
                            TurnQuoteExclusionDto.builder()
                                    .quoteRefId(generatedId.toString())
                                    .snapshotText(q.getSnapshotText())
                                    .excludeFromAutoKb(q.isExcludeFromAutoKb())
                                    .build());
                }
            }

            knowledgeIngestionService.ingestIfStillOnMain(
                    TurnIngestionRequest.builder()
                            .projectId(req.getProjectId())
                            .conversationId(req.getConversationId())
                            .mainStageId(req.getMainStageId())
                            .turnId(outcome.getTurnId())
                            .sourceRevision(outcome.getSourceRevision())
                            .title("Turn " + outcome.getSequenceNo())
                            .userContentBlocks(ingestionBlocks)
                            .quoteSnapshots(quoteSnapshots)
                            .assistantText(assistantText != null ? assistantText : "")
                            .build());
        } catch (RuntimeException ex) {
            log.warn(
                    "Auto-KB ingestion failed for committed Main turn {} (turn remains committed)",
                    result.getOutcome().getTurnId(),
                    ex);
        }
    }

    private ObjectNode buildCompletedUsageNode(
            InternalUsagePayload raw, CompiledContextResult compiled) {
        ObjectNode node = objectMapper.createObjectNode();
        if (raw != null && raw.getInputTokens() != null) {
            node.put("totalInputTokens", raw.getInputTokens());
        } else {
            node.put("totalInputTokens", compiled.getEstimatedInputTokens());
        }
        putNullableLong(node, "totalOutputTokens", raw != null ? raw.getOutputTokens() : null);
        putNullableLong(node, "totalThoughtTokens", raw != null ? raw.getReasoningTokens() : null);
        putNullableLong(node, "totalCachedTokens", raw != null ? raw.getCachedTokens() : null);
        putNullableLong(node, "totalTokens", raw != null ? raw.getTotalTokens() : null);
        return node;
    }

    private static void putNullableLong(ObjectNode node, String field, Long value) {
        if (value != null) {
            node.put(field, value);
        } else {
            node.putNull(field);
        }
    }

    private String serializeStarted(
            UUID requestId,
            DeclaredTier effectivePrivacy,
            QueuedChatInput queued,
            CompiledContextResult compiled) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("requestId", requestId.toString());
        node.put("effectivePrivacyTier", effectivePrivacy.name());
        node.put("mixedTierWarning", queued.isMixedTierWarning() || compiled.isMixedTierWarning());
        ArrayNode tasks = node.putArray("platformTasksInUnpaidTier");
        for (String t : queued.getPlatformTasksInUnpaidTier()) {
            tasks.add(t);
        }
        node.put("rolloverSuggested", compiled.isRolloverSuggested());
        node.put("estimatedInputTokens", compiled.getEstimatedInputTokens());
        return writeJson(node);
    }

    private String serializeRetrievalDegraded(
            UUID requestId,
            com.contextflow.context.dto.RetrievalStatus overallStatus,
            List<DegradedComponentDto> components) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("requestId", requestId.toString());
        String resolvedStatus =
                overallStatus != null && !"COMPLETE".equals(overallStatus.name())
                        ? overallStatus.name()
                        : "PARTIAL";
        node.put("overallStatus", resolvedStatus);
        ArrayNode arr = node.putArray("components");
        for (DegradedComponentDto c : components) {
            ObjectNode item = arr.addObject();
            item.put("component", c.getComponent().name());
            item.put("status", c.getStatus().name());
            item.put("reasonCode", c.getReasonCode());
        }
        node.put(
                "userMessage",
                "Một phần dữ liệu truy xuất tạm thời không khả dụng; phản hồi vẫn tiếp tục bằng ngữ cảnh hiện có.");
        return writeJson(node);
    }

    private static List<DegradedComponentDto> filterRealDegradedComponents(
            List<DegradedComponentDto> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<DegradedComponentDto> filtered = new ArrayList<>();
        for (DegradedComponentDto c : raw) {
            if (!SOT_NOT_CONFIGURED_REASON.equals(c.getReasonCode())) {
                filtered.add(c);
            }
        }
        return filtered;
    }

    private static List<ContentBlockDto> toCompileBlocks(List<ContentBlockInput> blocks) {
        List<ContentBlockDto> out = new ArrayList<>(blocks.size());
        for (ContentBlockInput b : blocks) {
            if ("QUOTE_REF".equals(b.getType())) {
                out.add(ContentBlockDto.quoteRefBlock(b.getQuoteRefId()));
            } else {
                out.add(ContentBlockDto.textBlock(b.getText()));
            }
        }
        return out;
    }

    private static DeclaredTier strictestPrivacy(DeclaredTier planned, PrivacyTier compiledTier) {
        DeclaredTier fromCompiled =
                switch (compiledTier) {
                    case FREE -> DeclaredTier.FREE;
                    case UNKNOWN -> DeclaredTier.UNKNOWN;
                    case PAID -> DeclaredTier.PAID;
                    case null -> planned;
                };
        if (planned == DeclaredTier.FREE || fromCompiled == DeclaredTier.FREE) {
            return DeclaredTier.FREE;
        }
        if (planned == DeclaredTier.UNKNOWN || fromCompiled == DeclaredTier.UNKNOWN) {
            return DeclaredTier.UNKNOWN;
        }
        return DeclaredTier.PAID;
    }

    private static String safeMessageForProblem(ErrorCode code) {
        return switch (code) {
            case PROJECT_DELETING -> "Dự án đang được xóa nên không thể xử lý yêu cầu.";
            case USER_CREDENTIAL_UNAVAILABLE ->
                    "Khóa API của bạn không còn khả dụng. Vui lòng cập nhật khóa trước khi thử lại.";
            case STAGE_CONTEXT_LIMIT, BRANCH_CONTEXT_LIMIT ->
                    "Hội thoại đã vượt giới hạn ngữ cảnh. Vui lòng chuyển sang Stage/Branch mới.";
            default -> "Yêu cầu không thể xử lý ở trạng thái hiện tại.";
        };
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to serialize chat worker event.", ex);
        }
    }
}
