package com.contextflow.conversation.service;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.conversation.dto.ConversationStatus;
import com.contextflow.conversation.dto.MainStageStatus;
import com.contextflow.conversation.entity.*;
import com.contextflow.conversation.repository.*;
import com.contextflow.identity.service.CurrentUserProvider;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ConversationScope {
    private final CurrentUserProvider identity;
    private final ProjectAccessRepository projects;
    private final ConversationRepository conversations;
    private final MainStageRepository stages;
    private final SubBranchRepository branches;
    private final TurnRepository turns;

    public void requireProject(UUID projectId, boolean write) {
        UUID owner = identity.getCurrentUserId();
        ProjectAccessRecord project =
                (write ? projects.findByIdForShare(projectId) : projects.findById(projectId))
                        .filter(p -> p.isVisibleTo(owner))
                        .orElseThrow(ApiProblem::missing);
        if (project.isDeleting())
            throw new ApiProblem(ErrorCode.PROJECT_DELETING, "Project is being deleted.");
        if (write && !"ACTIVE".equals(project.getStatus())) throw locked();
    }

    public void requireConversation(UUID projectId, UUID conversationId, boolean write) {
        requireProject(projectId, write);
        Conversation conversation =
                (write
                                ? conversations.findByIdAndProjectIdForUpdate(
                                        conversationId, projectId)
                                : conversations.findByIdAndProjectId(conversationId, projectId))
                        .filter(c -> c.getStatus() != ConversationStatus.DELETING)
                        .orElseThrow(ApiProblem::missing);
        if (write && conversation.getStatus() != ConversationStatus.ACTIVE) throw locked();
    }

    public MainStage stage(
            UUID projectId, UUID conversationId, UUID stageId, boolean allowReadOnly) {
        MainStage stage =
                stages.findByIdAndProjectId(stageId, projectId)
                        .filter(s -> s.getConversationId().equals(conversationId))
                        .orElseThrow(ApiProblem::missing);
        if (stage.getStatus() != MainStageStatus.ACTIVE
                && !(allowReadOnly && stage.getStatus() == MainStageStatus.LOCKED_READONLY))
            throw locked();
        return stage;
    }

    public SubBranch branch(UUID projectId, UUID conversationId, UUID branchId, boolean write) {
        SubBranch branch =
                branches.findByProjectIdAndConversationIdAndId(projectId, conversationId, branchId)
                        .filter(b -> b.getStatus() != ConversationStatus.DELETING)
                        .orElseThrow(ApiProblem::missing);
        stage(projectId, conversationId, branch.getMainStageId(), true);
        if (write && branch.getStatus() != ConversationStatus.ACTIVE) throw locked();
        return branch;
    }

    public Turn mainAnchor(UUID projectId, UUID conversationId, UUID stageId, UUID turnId) {
        Turn turn =
                turns.findByProjectIdAndConversationIdAndMainStageIdAndId(
                                projectId, conversationId, stageId, turnId)
                        .orElseThrow(ApiProblem::missing);
        if (turn.getSubBranchId() != null)
            throw ApiProblem.invalid(
                    "anchorTurnId must belong to Main. Nested sub-branches are forbidden.");
        return turn;
    }

    public static ApiProblem locked() {
        return new ApiProblem(
                ErrorCode.CHAT_SCOPE_LOCKED, "Conversation route is read-only or being deleted.");
    }
}
