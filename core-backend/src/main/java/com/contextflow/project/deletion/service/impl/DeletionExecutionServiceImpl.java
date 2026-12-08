package com.contextflow.project.deletion.service.impl;

import com.contextflow.ai.repository.AiRequestEventRecord;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.common.idempotency.WorkspaceOperation;
import com.contextflow.project.deletion.dto.DeletionSessionResponse;
import com.contextflow.project.deletion.dto.DeletionSessionStatus;
import com.contextflow.project.deletion.dto.DeletionStageStatus;
import com.contextflow.project.deletion.dto.DeletionTargetType;
import com.contextflow.project.deletion.repository.DeletionPurgeRepository;
import com.contextflow.project.deletion.repository.DeletionScopeRepository;
import com.contextflow.project.deletion.repository.DeletionSessionRepository;
import com.contextflow.project.deletion.repository.DeletionSessionRepository.DeletionSessionRecord;
import com.contextflow.project.deletion.repository.DeletionSessionRepository.DeletionStageItemRecord;
import com.contextflow.project.deletion.service.DeletionExecutionService;
import com.contextflow.project.service.ProjectService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DeletionExecutionServiceImpl implements DeletionExecutionService {
    private static final String EXECUTE_SCOPE = "DELETION_EXECUTE";

    private final ProjectService projects;
    private final WorkspaceOperation operations;
    private final DeletionSessionRepository sessionRepository;
    private final DeletionScopeRepository scopeRepository;
    private final DeletionPurgeRepository purgeRepository;
    private final DeletionAbortPublisher abortPublisher;
    private final DeletionSessionResponseAssembler assembler;

    @Override
    @Transactional
    public DeletionSessionResponse executeSession(
            UUID projectId, UUID sessionId, String idempotencyKey) {
        projects.requireAccessible(projectId);
        return operations.execute(
                projectId,
                EXECUTE_SCOPE,
                idempotencyKey,
                Map.of("projectId", projectId.toString(), "sessionId", sessionId.toString()),
                200,
                DeletionSessionResponse.class,
                () -> executeAtomically(projectId, sessionId));
    }

    private DeletionSessionResponse executeAtomically(UUID projectId, UUID sessionId) {
        DeletionSessionRecord session =
                sessionRepository
                        .findSession(projectId, sessionId, true)
                        .orElseThrow(ApiProblem::missing);
        if (session.getTargetType() == DeletionTargetType.PROJECT) {
            throw new ApiProblem(
                    ErrorCode.CHAT_SCOPE_LOCKED, "Project deletion uses DELETE /projects/{id}.");
        }
        if (session.getStatus() != DeletionSessionStatus.READY_FOR_CONFIRM) {
            throw new ApiProblem(
                    ErrorCode.CHAT_SCOPE_LOCKED,
                    "All stages must be SAVED or SKIPPED before executing deletion.");
        }

        List<DeletionStageItemRecord> items =
                sessionRepository.findStageItems(projectId, sessionId, true);
        boolean allResolved =
                items.stream()
                        .allMatch(i ->
                                i.getStageStatus() == DeletionStageStatus.SAVED
                                        || i.getStageStatus() == DeletionStageStatus.SKIPPED);
        if (!allResolved) {
            throw new ApiProblem(
                    ErrorCode.CHAT_SCOPE_LOCKED,
                    "All stages must be SAVED or SKIPPED before executing deletion.");
        }

        sessionRepository.updateSessionStatus(
                projectId, sessionId, DeletionSessionStatus.EXECUTING, false);

        List<AiRequestEventRecord> cancelled =
                session.getTargetType() == DeletionTargetType.CONVERSATION
                        ? scopeRepository.cancelOpenChatRequestsForConversation(
                                projectId, session.getTargetId(), "CONVERSATION_DELETED")
                        : scopeRepository.cancelOpenChatRequestsForStage(
                                projectId, session.getTargetId(), "MAIN_STAGE_DELETED");
        abortPublisher.publishAfterCommit(cancelled);

        List<UUID> stageIds = items.stream().map(DeletionStageItemRecord::getMainStageId).toList();
        purgeRepository.executeScopeDeletion(session, stageIds);

        DeletionSessionRecord completed =
                sessionRepository.updateSessionStatus(
                        projectId, sessionId, DeletionSessionStatus.COMPLETED, true);
        return assembler.toResponse(completed, items);
    }
}
