package com.contextflow.project.deletion.service.impl;

import com.contextflow.ai.repository.AiRequestEventRecord;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.common.idempotency.WorkspaceOperation;
import com.contextflow.identity.service.CurrentUserProvider;
import com.contextflow.project.deletion.dto.DeletionAcceptedResponse;
import com.contextflow.project.deletion.dto.DeletionSessionStatus;
import com.contextflow.project.deletion.dto.DeletionTargetType;
import com.contextflow.project.deletion.dto.ProjectDeletionPreviewResponse;
import com.contextflow.project.deletion.dto.ProjectDeletionRequest;
import com.contextflow.project.deletion.repository.DeletionJobRepository;
import com.contextflow.project.deletion.repository.DeletionScopeRepository;
import com.contextflow.project.deletion.repository.DeletionScopeRepository.ProjectRow;
import com.contextflow.project.deletion.repository.DeletionSessionRepository;
import com.contextflow.project.deletion.service.ProjectDeletionService;
import com.contextflow.project.dto.ProjectStatus;
import com.contextflow.project.entity.Project;
import com.contextflow.project.service.ProjectService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProjectDeletionServiceImpl implements ProjectDeletionService {
    private static final String DELETE_SCOPE = "PROJECT_DELETE";

    private final ProjectService projects;
    private final CurrentUserProvider identity;
    private final WorkspaceOperation operations;
    private final DeletionScopeRepository scopeRepository;
    private final DeletionSessionRepository sessionRepository;
    private final DeletionJobRepository jobRepository;
    private final DeletionAbortPublisher abortPublisher;

    @Override
    @Transactional(readOnly = true)
    public ProjectDeletionPreviewResponse preview(UUID projectId) {
        Project project = projects.requireAccessible(projectId);
        return scopeRepository.countProjectResources(project.getId(), project.getName());
    }

    @Override
    @Transactional
    public DeletionAcceptedResponse initiateDelete(
            UUID projectId, String idempotencyKey, ProjectDeletionRequest request) {
        UUID userId = identity.getCurrentUserId();
        ProjectRow project =
                scopeRepository
                        .findOwnedProject(projectId, userId, true)
                        .orElseThrow(ApiProblem::missing);
        return operations.execute(
                projectId,
                DELETE_SCOPE,
                idempotencyKey,
                Map.of(
                        "projectId", projectId.toString(),
                        "confirmProjectName", request.getConfirmProjectName()),
                202,
                DeletionAcceptedResponse.class,
                () -> startProjectDeletion(userId, project, request.getConfirmProjectName()));
    }

    private DeletionAcceptedResponse startProjectDeletion(
            UUID userId, ProjectRow project, String confirmName) {
        if (project.getStatus() == ProjectStatus.DELETED) {
            throw ApiProblem.missing();
        }
        if (project.getStatus() == ProjectStatus.DELETING) {
            throw new ApiProblem(ErrorCode.PROJECT_DELETING, "Project is being deleted.");
        }
        if (!project.getName().equals(confirmName)) {
            throw ApiProblem.invalid("Confirmation project name does not match.");
        }
        UUID projectId = project.getId();
        scopeRepository.markProjectStatus(projectId, ProjectStatus.DELETING);
        List<AiRequestEventRecord> cancelled =
                scopeRepository.cancelOpenChatRequestsForProject(projectId, "PROJECT_DELETING");
        abortPublisher.publishAfterCommit(cancelled);

        UUID sessionId = UUID.randomUUID();
        sessionRepository.insertSession(
                sessionId,
                projectId,
                userId,
                DeletionTargetType.PROJECT,
                projectId,
                DeletionSessionStatus.EXECUTING,
                null);
        UUID jobId =
                jobRepository.insertCleanupJob(UUID.randomUUID(), projectId, userId, sessionId);
        return DeletionAcceptedResponse.builder()
                .deletionSessionId(sessionId)
                .jobId(jobId)
                .projectId(projectId)
                .status(ProjectStatus.DELETING.name())
                .build();
    }
}
