package com.contextflow.project.deletion.service.impl;

import com.contextflow.ai.repository.AiRequestEventRecord;
import com.contextflow.ai.repository.GenerateSourceTurn;
import com.contextflow.ai.service.ContinuityEpochService;
import com.contextflow.ai.service.GenerationTask;
import com.contextflow.ai.service.TaskModelConfig;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.common.idempotency.OperationReceiptService;
import com.contextflow.credential.entity.AiCredential;
import com.contextflow.credential.service.PlatformJobCredential;
import com.contextflow.identity.service.CurrentUserProvider;
import com.contextflow.knowledge.dto.KnowledgeItemType;
import com.contextflow.knowledge.service.BranchKnowledgeService;
import com.contextflow.project.deletion.dto.ConfirmDeletionKnowledgeRequest;
import com.contextflow.project.deletion.dto.DeletionKnowledgeUnitInput;
import com.contextflow.project.deletion.dto.DeletionSessionResponse;
import com.contextflow.project.deletion.dto.DeletionSessionStatus;
import com.contextflow.project.deletion.dto.DeletionSkipRequest;
import com.contextflow.project.deletion.dto.DeletionStageStatus;
import com.contextflow.project.deletion.dto.DeletionTargetType;
import com.contextflow.project.deletion.repository.DeletionJobRepository;
import com.contextflow.project.deletion.repository.DeletionScopeRepository;
import com.contextflow.project.deletion.repository.DeletionScopeRepository.ConversationRow;
import com.contextflow.project.deletion.repository.DeletionScopeRepository.MainStageRow;
import com.contextflow.project.deletion.repository.DeletionSessionRepository;
import com.contextflow.project.deletion.repository.DeletionSessionRepository.DeletionSessionRecord;
import com.contextflow.project.deletion.repository.DeletionSessionRepository.DeletionStageItemRecord;
import com.contextflow.project.deletion.service.DeletionSessionService;
import com.contextflow.project.service.ProjectService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class DeletionSessionServiceImpl implements DeletionSessionService {
    private static final String TASK_TYPE = GenerationTask.MAIN_STAGE_CONDENSATION.name();

    private final ProjectService projects;
    private final CurrentUserProvider identity;
    private final DeletionScopeRepository scopeRepository;
    private final DeletionSessionRepository sessionRepository;
    private final DeletionJobRepository jobRepository;
    private final DeletionSessionResponseAssembler assembler;
    private final PlatformJobCredential credentials;
    private final ContinuityEpochService models;
    private final OperationReceiptService hashing;
    private final BranchKnowledgeService knowledge;
    private final DeletionAbortPublisher abortPublisher;
    private final PlatformTransactionManager transactionManager;
    private final ObjectMapper json;

    @Override
    @Transactional
    public DeletionSessionResponse startMainStageSession(
            UUID projectId, UUID conversationId, UUID stageId) {
        projects.requireAccessible(projectId);
        ConversationRow conversation =
                scopeRepository
                        .lockConversation(projectId, conversationId)
                        .orElseThrow(ApiProblem::missing);
        if ("DELETING".equals(conversation.getStatus())) {
            throw new ApiProblem(
                    ErrorCode.CHAT_SCOPE_LOCKED, "Conversation deletion is already in progress.");
        }
        MainStageRow stage =
                scopeRepository
                        .lockMainStage(projectId, conversationId, stageId)
                        .orElseThrow(ApiProblem::missing);
        if ("DELETION_PREPARING".equals(stage.getStatus())
                || "DELETING".equals(stage.getStatus())) {
            throw new ApiProblem(
                    ErrorCode.CHAT_SCOPE_LOCKED, "Main stage deletion is already in progress.");
        }

        List<AiRequestEventRecord> cancelled =
                scopeRepository.cancelOpenChatRequestsForStage(
                        projectId, stageId, "MAIN_STAGE_DELETION_PREPARING");
        abortPublisher.publishAfterCommit(cancelled);

        scopeRepository.markStageDeletionPreparing(projectId, stageId, stage.getStatus());

        UUID userId = identity.getCurrentUserId();
        UUID sessionId = UUID.randomUUID();
        DeletionSessionRecord session =
                sessionRepository.insertSession(
                        sessionId,
                        projectId,
                        userId,
                        DeletionTargetType.MAIN_STAGE,
                        stageId,
                        DeletionSessionStatus.PREPARING,
                        null);
        enqueueStageCondensation(projectId, userId, sessionId, conversationId, stage);
        return loadAssembled(projectId, session);
    }

    @Override
    @Transactional
    public DeletionSessionResponse startConversationSession(UUID projectId, UUID conversationId) {
        projects.requireAccessible(projectId);
        ConversationRow conversation =
                scopeRepository
                        .lockConversation(projectId, conversationId)
                        .orElseThrow(ApiProblem::missing);
        if ("DELETING".equals(conversation.getStatus())) {
            throw new ApiProblem(
                    ErrorCode.CHAT_SCOPE_LOCKED, "Conversation deletion is already in progress.");
        }
        List<MainStageRow> stages =
                scopeRepository.lockMainStagesForConversation(projectId, conversationId);
        for (MainStageRow stage : stages) {
            if ("DELETION_PREPARING".equals(stage.getStatus())
                    || "DELETING".equals(stage.getStatus())) {
                throw new ApiProblem(
                        ErrorCode.CHAT_SCOPE_LOCKED,
                        "A stage deletion is already in progress for this conversation.");
            }
        }

        List<AiRequestEventRecord> cancelled =
                scopeRepository.cancelOpenChatRequestsForConversation(
                        projectId, conversationId, "CONVERSATION_DELETING");
        abortPublisher.publishAfterCommit(cancelled);

        scopeRepository.updateConversationStatus(projectId, conversationId, "DELETING");

        UUID userId = identity.getCurrentUserId();
        UUID sessionId = UUID.randomUUID();
        DeletionSessionStatus initialStatus =
                stages.isEmpty()
                        ? DeletionSessionStatus.READY_FOR_CONFIRM
                        : DeletionSessionStatus.PREPARING;
        DeletionSessionRecord session =
                sessionRepository.insertSession(
                        sessionId,
                        projectId,
                        userId,
                        DeletionTargetType.CONVERSATION,
                        conversationId,
                        initialStatus,
                        conversation.getStatus());

        for (MainStageRow stage : stages) {
            scopeRepository.markStageDeletionPreparing(projectId, stage.getId(), stage.getStatus());
            enqueueStageCondensation(projectId, userId, sessionId, conversationId, stage);
        }
        return loadAssembled(projectId, session);
    }

    @Override
    @Transactional(readOnly = true)
    public DeletionSessionResponse getSession(UUID projectId, UUID sessionId) {
        projects.requireAccessible(projectId);
        DeletionSessionRecord session =
                sessionRepository
                        .findSession(projectId, sessionId, false)
                        .orElseThrow(ApiProblem::missing);
        return loadAssembled(projectId, session);
    }

    @Override
    @Transactional
    public DeletionSessionResponse retryStage(UUID projectId, UUID sessionId, UUID stageId) {
        projects.requireAccessible(projectId);
        DeletionSessionRecord session = requireMutableScopeSession(projectId, sessionId);
        DeletionStageItemRecord item =
                sessionRepository
                        .findStageItem(projectId, sessionId, stageId, true)
                        .orElseThrow(ApiProblem::missing);

        if (item.getStageStatus() == DeletionStageStatus.PENDING
                || item.getStageStatus() == DeletionStageStatus.PROCESSING) {
            return loadAssembled(projectId, session);
        }
        if (item.getStageStatus() != DeletionStageStatus.FAILED) {
            throw new ApiProblem(
                    ErrorCode.CHAT_SCOPE_LOCKED, "Only FAILED deletion stages can be retried.");
        }

        UUID userId = identity.getCurrentUserId();
        UUID conversationId = resolveConversationId(projectId, session, item.getMainStageId());
        List<GenerateSourceTurn> turns = scopeRepository.loadMainStageTurns(projectId, stageId);
        ObjectNode basePayload =
                baseJobPayload(
                        sessionId,
                        conversationId,
                        stageId,
                        item.getStageTitle(),
                        item.getStageOrder());

        if (turns.isEmpty()) {
            UUID jobId =
                    jobRepository.insertCondensationJobWithStatus(
                            UUID.randomUUID(),
                            projectId,
                            userId,
                            stageId,
                            "REVIEW_REQUIRED",
                            null,
                            basePayload,
                            null);
            sessionRepository.updateStageItem(
                    projectId,
                    sessionId,
                    stageId,
                    DeletionStageStatus.REVIEW_REQUIRED,
                    jobId,
                    false);
        } else {
            UUID jobId =
                    createPendingCondensationJob(projectId, userId, stageId, basePayload, turns);
            sessionRepository.updateStageItem(
                    projectId, sessionId, stageId, DeletionStageStatus.PENDING, jobId, false);
        }
        session =
                sessionRepository.updateSessionStatus(
                        projectId, sessionId, DeletionSessionStatus.PREPARING, false);
        return loadAssembled(projectId, session);
    }

    @Override
    @Transactional
    public DeletionSessionResponse confirmKnowledge(
            UUID projectId, UUID sessionId, UUID stageId, ConfirmDeletionKnowledgeRequest request) {
        projects.requireAccessible(projectId);
        DeletionSessionRecord session = requireMutableScopeSession(projectId, sessionId);
        DeletionStageItemRecord item =
                sessionRepository
                        .findStageItem(projectId, sessionId, stageId, true)
                        .orElseThrow(ApiProblem::missing);

        if (item.getStageStatus() != DeletionStageStatus.REVIEW_REQUIRED) {
            throw new ApiProblem(
                    ErrorCode.CHAT_SCOPE_LOCKED,
                    "Stage knowledge can only be confirmed when REVIEW_REQUIRED.");
        }

        UUID jobId = item.getCondensationJobId();
        ObjectNode payload =
                jobId != null
                        ? jobRepository
                                .findJob(projectId, jobId, true)
                                .map(j -> j.getPayload().deepCopy())
                                .orElseGet(() ->
                                        baseJobPayload(
                                                sessionId,
                                                null,
                                                stageId,
                                                item.getStageTitle(),
                                                item.getStageOrder()))
                        : baseJobPayload(
                                sessionId,
                                null,
                                stageId,
                                item.getStageTitle(),
                                item.getStageOrder());

        ArrayNode savedIdsNode = json.createArrayNode();
        for (DeletionKnowledgeUnitInput unit : request.getItems()) {
            UUID savedId =
                    knowledge.save(
                            projectId,
                            null,
                            null,
                            null,
                            null,
                            KnowledgeItemType.CONDENSED_CONTEXT_NOTE,
                            unit.getTitle().trim(),
                            unit.getContent().trim());
            savedIdsNode.add(savedId.toString());
        }
        payload.set("savedKnowledgeItemIds", savedIdsNode);

        if (jobId != null) {
            jobRepository.finishJob(projectId, jobId, payload, "COMPLETED", null);
        } else {
            jobId =
                    jobRepository.insertCondensationJobWithStatus(
                            UUID.randomUUID(),
                            projectId,
                            identity.getCurrentUserId(),
                            stageId,
                            "COMPLETED",
                            null,
                            payload,
                            null);
        }

        sessionRepository.updateStageItem(
                projectId,
                sessionId,
                stageId,
                DeletionStageStatus.SAVED,
                jobId,
                item.isSkipWarningAcknowledged());
        if (sessionRepository.areAllStagesResolved(projectId, sessionId)) {
            session =
                    sessionRepository.updateSessionStatus(
                            projectId, sessionId, DeletionSessionStatus.READY_FOR_CONFIRM, false);
        }
        return loadAssembled(projectId, session);
    }

    @Override
    @Transactional
    public DeletionSessionResponse skipStage(
            UUID projectId, UUID sessionId, UUID stageId, DeletionSkipRequest request) {
        if (!Boolean.TRUE.equals(request.getSkipWarningAcknowledged())) {
            throw ApiProblem.invalid("skipWarningAcknowledged must be true to skip condensation.");
        }
        projects.requireAccessible(projectId);
        DeletionSessionRecord session = requireMutableScopeSession(projectId, sessionId);
        DeletionStageItemRecord item =
                sessionRepository
                        .findStageItem(projectId, sessionId, stageId, true)
                        .orElseThrow(ApiProblem::missing);

        if (item.getStageStatus() == DeletionStageStatus.SKIPPED) {
            return loadAssembled(projectId, session);
        }
        if (item.getStageStatus() == DeletionStageStatus.SAVED) {
            throw new ApiProblem(ErrorCode.CHAT_SCOPE_LOCKED, "Saved stages cannot be skipped.");
        }

        jobRepository.cancelNonTerminalJob(projectId, item.getCondensationJobId());
        sessionRepository.updateStageItem(
                projectId,
                sessionId,
                stageId,
                DeletionStageStatus.SKIPPED,
                item.getCondensationJobId(),
                true);
        if (sessionRepository.areAllStagesResolved(projectId, sessionId)) {
            session =
                    sessionRepository.updateSessionStatus(
                            projectId, sessionId, DeletionSessionStatus.READY_FOR_CONFIRM, false);
        }
        return loadAssembled(projectId, session);
    }

    @Override
    @Transactional
    public DeletionSessionResponse cancelSession(UUID projectId, UUID sessionId) {
        projects.requireAccessible(projectId);
        DeletionSessionRecord session =
                sessionRepository
                        .findSession(projectId, sessionId, true)
                        .orElseThrow(ApiProblem::missing);
        if (session.getTargetType() == DeletionTargetType.PROJECT) {
            throw new ApiProblem(
                    ErrorCode.CHAT_SCOPE_LOCKED, "Project deletion cannot be cancelled.");
        }
        if (session.getStatus() == DeletionSessionStatus.CANCELLED) {
            return loadAssembled(projectId, session);
        }
        if (session.getStatus() != DeletionSessionStatus.PREPARING
                && session.getStatus() != DeletionSessionStatus.READY_FOR_CONFIRM) {
            throw new ApiProblem(
                    ErrorCode.CHAT_SCOPE_LOCKED, "Deletion session can no longer be cancelled.");
        }

        List<DeletionStageItemRecord> items =
                sessionRepository.findStageItems(projectId, sessionId, true);
        for (DeletionStageItemRecord item : items) {
            jobRepository.cancelNonTerminalJob(projectId, item.getCondensationJobId());
            scopeRepository.restoreStagePreviousStatus(
                    projectId, item.getMainStageId(), item.getPreviousStageStatus());
        }
        if (session.getTargetType() == DeletionTargetType.CONVERSATION
                && session.getPreviousConversationStatus() != null) {
            scopeRepository.updateConversationStatus(
                    projectId, session.getTargetId(), session.getPreviousConversationStatus());
        }
        session =
                sessionRepository.updateSessionStatus(
                        projectId, sessionId, DeletionSessionStatus.CANCELLED, true);
        return assembler.toResponse(session, items);
    }

    private void enqueueStageCondensation(
            UUID projectId, UUID userId, UUID sessionId, UUID conversationId, MainStageRow stage) {
        List<GenerateSourceTurn> turns =
                scopeRepository.loadMainStageTurns(projectId, stage.getId());
        ObjectNode basePayload =
                baseJobPayload(
                        sessionId,
                        conversationId,
                        stage.getId(),
                        stage.getTitle(),
                        stage.getStageOrder());

        if (turns.isEmpty()) {
            UUID jobId =
                    jobRepository.insertCondensationJobWithStatus(
                            UUID.randomUUID(),
                            projectId,
                            userId,
                            stage.getId(),
                            "REVIEW_REQUIRED",
                            null,
                            basePayload,
                            null);
            sessionRepository.insertStageItem(
                    UUID.randomUUID(),
                    sessionId,
                    projectId,
                    stage.getId(),
                    stage.getStatus(),
                    DeletionStageStatus.REVIEW_REQUIRED,
                    jobId);
            return;
        }

        try {
            UUID jobId =
                    createPendingCondensationJob(
                            projectId, userId, stage.getId(), basePayload, turns);
            sessionRepository.insertStageItem(
                    UUID.randomUUID(),
                    sessionId,
                    projectId,
                    stage.getId(),
                    stage.getStatus(),
                    DeletionStageStatus.PENDING,
                    jobId);
        } catch (ApiProblem ex) {
            if (ex.code() != ErrorCode.PLATFORM_CREDENTIAL_UNAVAILABLE) {
                throw ex;
            }
            UUID failedJobId =
                    jobRepository.insertCondensationJobWithStatus(
                            UUID.randomUUID(),
                            projectId,
                            userId,
                            stage.getId(),
                            "FAILED",
                            ErrorCode.PLATFORM_CREDENTIAL_UNAVAILABLE.name(),
                            basePayload,
                            null);
            sessionRepository.insertStageItem(
                    UUID.randomUUID(),
                    sessionId,
                    projectId,
                    stage.getId(),
                    stage.getStatus(),
                    DeletionStageStatus.FAILED,
                    failedJobId);
        }
    }

    private UUID createPendingCondensationJob(
            UUID projectId,
            UUID userId,
            UUID stageId,
            ObjectNode payload,
            List<GenerateSourceTurn> turns) {
        TransactionTemplate preflightTx = new TransactionTemplate(transactionManager);
        preflightTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        preflightTx.setReadOnly(true);
        AiCredential credential = preflightTx.execute(tx -> credentials.preflight(userId));
        TaskModelConfig config = models.resolveChatModelConfig(TASK_TYPE);
        if (!"PLATFORM".equals(config.getCredentialOwnerScope())
                || !"INTERACTIONS".equals(config.getApiInterface())) {
            throw new ApiProblem(
                    ErrorCode.PROVIDER_UNAVAILABLE,
                    "Main stage condensation is not configured for Platform Interactions.");
        }
        payload.put("model", config.getPrimaryModel())
                .put("apiInterface", config.getApiInterface())
                .put("provider", config.getProvider())
                .put("credentialId", credential.getId().toString())
                .put("credentialVersion", credential.getCredentialVersion());
        payload.set(
                "turnIds",
                json.valueToTree(turns.stream().map(GenerateSourceTurn::getId).toList()));
        byte[] fingerprint = hashing.canonicalHash(List.of(TASK_TYPE, stageId, turns));
        return jobRepository.insertCondensationJob(
                UUID.randomUUID(), projectId, userId, stageId, payload, fingerprint);
    }

    private DeletionSessionRecord requireMutableScopeSession(UUID projectId, UUID sessionId) {
        DeletionSessionRecord session =
                sessionRepository
                        .findSession(projectId, sessionId, true)
                        .orElseThrow(ApiProblem::missing);
        if (session.getTargetType() == DeletionTargetType.PROJECT) {
            throw new ApiProblem(
                    ErrorCode.CHAT_SCOPE_LOCKED, "Operation is not valid for project deletion.");
        }
        if (session.getStatus() != DeletionSessionStatus.PREPARING
                && session.getStatus() != DeletionSessionStatus.READY_FOR_CONFIRM) {
            throw new ApiProblem(
                    ErrorCode.CHAT_SCOPE_LOCKED, "Deletion session is not open for preparation.");
        }
        return session;
    }

    private UUID resolveConversationId(
            UUID projectId, DeletionSessionRecord session, UUID stageId) {
        if (session.getTargetType() == DeletionTargetType.CONVERSATION) {
            return session.getTargetId();
        }
        return scopeRepository
                .lockMainStageById(projectId, stageId)
                .map(MainStageRow::getConversationId)
                .orElse(null);
    }

    private ObjectNode baseJobPayload(
            UUID sessionId, UUID conversationId, UUID stageId, String stageTitle, int stageOrder) {
        ObjectNode node =
                json.createObjectNode()
                        .put("sessionId", sessionId.toString())
                        .put("stageId", stageId.toString())
                        .put("stageTitle", stageTitle == null ? "" : stageTitle)
                        .put("stageOrder", stageOrder);
        if (conversationId != null) {
            node.put("conversationId", conversationId.toString());
        }
        return node;
    }

    private DeletionSessionResponse loadAssembled(UUID projectId, DeletionSessionRecord session) {
        return assembler.toResponse(
                session, sessionRepository.findStageItems(projectId, session.getId(), false));
    }
}
