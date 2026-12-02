package com.contextflow.ai.service;

import com.contextflow.ai.dto.CancelResultResponse;
import com.contextflow.ai.dto.ChatAcceptedResponse;
import com.contextflow.ai.dto.ChatCreateRequest;
import com.contextflow.ai.dto.RequestStatusResponse;
import com.contextflow.ai.repository.AiRequestEventRepository;
import com.contextflow.ai.repository.ChatRequestRepository;
import com.contextflow.ai.repository.ChatRequestRepository.LockedRequestForCancel;
import com.contextflow.ai.repository.ChatRequestRepository.OwnedRequestStatusRow;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.common.idempotency.OperationReceiptRecord;
import com.contextflow.common.idempotency.OperationReceiptService;
import com.contextflow.context.repository.ContextSourceRepository;
import com.contextflow.context.repository.ProjectScopeRecord;
import com.contextflow.credential.service.PlannedChatPrivacy;
import com.contextflow.identity.service.CurrentUserProvider;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class ChatOrchestratorService {
    public static final String OPERATION_SCOPE_CHAT = "CHAT_REQUEST";
    private static final Duration RECEIPT_TTL = Duration.ofHours(24);

    private final CurrentUserProvider currentUserProvider;
    private final OperationReceiptService receiptService;
    private final ChatPrecheckService precheckService;
    private final ChatRequestRepository chatRequestRepository;
    private final ContextSourceRepository contextSourceRepository;
    private final AiRequestEventRepository aiRequestEventRepository;
    private final SseEventBroadcaster sseEventBroadcaster;
    private final ActiveStreamCancelRegistry cancelRegistry;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public RequestStatusResponse getRequestStatus(UUID requestId) {
        UUID userId = currentUserProvider.getCurrentUserId();
        OwnedRequestStatusRow row =
                chatRequestRepository
                        .findOwnedRequestStatus(requestId, userId)
                        .filter(found -> !"DELETED".equals(found.getProjectStatus()))
                        .orElseThrow(ApiProblem::missing);
        if ("DELETING".equals(row.getProjectStatus())) {
            throw new ApiProblem(ErrorCode.PROJECT_DELETING, "Project is being deleted.");
        }
        return row.getResponse();
    }

    public CancelResultResponse cancelChatRequest(UUID requestId) {
        UUID userId = currentUserProvider.getCurrentUserId();
        CancelResultResponse result =
                transactionTemplate.execute(status -> {
                    LockedRequestForCancel row =
                            chatRequestRepository
                                    .lockOwnedRequestForCancel(requestId, userId)
                                    .filter(found -> !"DELETED".equals(found.getProjectStatus()))
                                    .orElseThrow(ApiProblem::missing);
                    if ("DELETING".equals(row.getProjectStatus())) {
                        throw new ApiProblem(
                                ErrorCode.PROJECT_DELETING, "Project is being deleted.");
                    }
                    if ("COMPLETED".equals(row.getStatus())
                            || "FAILED".equals(row.getStatus())
                            || "CANCELLED".equals(row.getStatus())) {
                        return CancelResultResponse.builder()
                                .requestId(requestId)
                                .status(row.getStatus())
                                .alreadyTerminal(true)
                                .build();
                    }
                    Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
                    long eventId =
                            chatRequestRepository.markCancelledAndAppendEvent(
                                    requestId, "USER_CANCELLED", now);
                    if (eventId > 0) {
                        aiRequestEventRepository
                                .findEvent(requestId, eventId)
                                .ifPresent(sseEventBroadcaster::publishAfterCommit);
                    }
                    return CancelResultResponse.builder()
                            .requestId(requestId)
                            .status("CANCELLED")
                            .alreadyTerminal(false)
                            .build();
                });
        if (result != null
                && "CANCELLED".equals(result.getStatus())
                && !result.isAlreadyTerminal()) {
            cancelRegistry.cancel(requestId);
        }
        return result;
    }

    public ChatAcceptedResponse acceptChatRequest(
            String idempotencyKey, ChatCreateRequest request) {
        UUID userId = currentUserProvider.getCurrentUserId();
        String validKey = receiptService.requireValidKey(idempotencyKey);
        byte[] payloadHash = receiptService.canonicalHash(request);

        Optional<OperationReceiptRecord> replay =
                receiptService.findReplay(userId, OPERATION_SCOPE_CHAT, validKey, payloadHash);
        if (replay.isPresent()) {
            ensureProjectStillReadable(userId, request.getProjectId());
            return deserializeAccepted(replay.get());
        }

        UUID correlationId = resolveCorrelationId();
        try {
            return transactionTemplate.execute(status ->
                    acceptInTransaction(userId, validKey, payloadHash, correlationId, request));
        } catch (DataIntegrityViolationException conflict) {
            return receiptService
                    .findReplay(userId, OPERATION_SCOPE_CHAT, validKey, payloadHash)
                    .map(record -> {
                        ensureProjectStillReadable(userId, request.getProjectId());
                        return deserializeAccepted(record);
                    })
                    .orElseThrow(() ->
                            new ApiProblem(
                                    ErrorCode.CHAT_REQUEST_IN_PROGRESS,
                                    "Another chat request is already active on this route."));
        }
    }

    private ChatAcceptedResponse acceptInTransaction(
            UUID userId,
            String validKey,
            byte[] payloadHash,
            UUID correlationId,
            ChatCreateRequest request) {
        ChatPrecheckResult precheck = precheckService.validateAndResolve(userId, request);
        PlannedChatPrivacy privacy = precheck.getPrivacy();

        UUID requestId = UUID.randomUUID();
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        String base = "/api/v1/ai/requests/" + requestId;

        ChatAcceptedResponse accepted =
                ChatAcceptedResponse.builder()
                        .requestId(requestId)
                        .correlationId(correlationId)
                        .status("ACCEPTED")
                        .effectivePrivacyTierPlanned(privacy.getEffectivePrivacyTierPlanned())
                        .eventsUrl(base + "/events")
                        .statusUrl(base)
                        .cancelUrl(base + "/cancel")
                        .createdAt(now)
                        .build();

        QueuedChatInput queued =
                QueuedChatInput.builder()
                        .userContentBlocks(request.getUserContentBlocks())
                        .resolvedQuotes(precheck.getResolvedQuotes())
                        .resolvedMainReferences(precheck.getResolvedMainReferences())
                        .resolvedExplicitReferences(precheck.getResolvedExplicitReferences())
                        .userCredentialId(privacy.getUserCredentialId())
                        .userCredentialVersion(privacy.getUserCredentialVersion())
                        .userTier(privacy.getUserTier())
                        .platformCredentialId(privacy.getPlatformCredentialId())
                        .platformCredentialVersion(privacy.getPlatformCredentialVersion())
                        .platformTier(privacy.getPlatformTier())
                        .effectivePrivacyTierPlanned(privacy.getEffectivePrivacyTierPlanned())
                        .mixedTierWarning(privacy.isMixedTierWarning())
                        .platformTasksInUnpaidTier(privacy.getPlatformTasksInUnpaidTier())
                        .softCapTokens(precheck.getSoftCapTokens())
                        .build();

        ObjectNode acceptedEvent = objectMapper.createObjectNode();
        acceptedEvent.put("requestId", requestId.toString());
        acceptedEvent.put("status", "ACCEPTED");
        acceptedEvent.put("projectId", request.getProjectId().toString());
        acceptedEvent.put("mainStageId", request.getMainStageId().toString());
        if (request.getSubBranchId() != null) {
            acceptedEvent.put("subBranchId", request.getSubBranchId().toString());
        } else {
            acceptedEvent.putNull("subBranchId");
        }

        chatRequestRepository.insertAcceptedRequest(
                requestId,
                userId,
                request.getProjectId(),
                request.getConversationId(),
                request.getMainStageId(),
                request.getSubBranchId(),
                precheck.getEpoch().getId(),
                validKey,
                payloadHash,
                correlationId,
                toJson(queued),
                toJson(acceptedEvent),
                now);

        receiptService.recordReceipt(
                userId,
                request.getProjectId(),
                OPERATION_SCOPE_CHAT,
                validKey,
                payloadHash,
                202,
                accepted,
                RECEIPT_TTL);

        eventPublisher.publishEvent(new ChatRequestAcceptedEvent(requestId));
        return accepted;
    }

    private void ensureProjectStillReadable(UUID userId, UUID projectId) {
        ProjectScopeRecord project =
                contextSourceRepository
                        .findProjectScope(projectId)
                        .filter(p ->
                                userId.equals(p.getOwnerUserId())
                                        && !"DELETED".equals(p.getStatus()))
                        .orElseThrow(ApiProblem::missing);
        if ("DELETING".equals(project.getStatus())) {
            throw new ApiProblem(ErrorCode.PROJECT_DELETING, "Project is being deleted.");
        }
    }

    private ChatAcceptedResponse deserializeAccepted(OperationReceiptRecord record) {
        try {
            return objectMapper.treeToValue(record.getResultRef(), ChatAcceptedResponse.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Corrupted idempotency receipt payload.", ex);
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to serialize chat request payload.", ex);
        }
    }

    private static UUID resolveCorrelationId() {
        String raw = MDC.get("correlationId");
        if (raw != null && !raw.isBlank()) {
            try {
                return UUID.fromString(raw);
            } catch (IllegalArgumentException ignored) {
                // Fall back to a fresh UUID when no HTTP correlation filter populated MDC.
            }
        }
        return UUID.randomUUID();
    }
}
