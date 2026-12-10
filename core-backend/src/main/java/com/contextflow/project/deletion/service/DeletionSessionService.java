package com.contextflow.project.deletion.service;

import com.contextflow.project.deletion.dto.ConfirmDeletionKnowledgeRequest;
import com.contextflow.project.deletion.dto.DeletionSessionResponse;
import com.contextflow.project.deletion.dto.DeletionSkipRequest;
import java.util.UUID;

public interface DeletionSessionService {
    DeletionSessionResponse startMainStageSession(
            UUID projectId, UUID conversationId, UUID stageId);

    DeletionSessionResponse startConversationSession(UUID projectId, UUID conversationId);

    DeletionSessionResponse getSession(UUID projectId, UUID sessionId);

    DeletionSessionResponse retryStage(UUID projectId, UUID sessionId, UUID stageId);

    DeletionSessionResponse confirmKnowledge(
            UUID projectId, UUID sessionId, UUID stageId, ConfirmDeletionKnowledgeRequest request);

    DeletionSessionResponse skipStage(
            UUID projectId, UUID sessionId, UUID stageId, DeletionSkipRequest request);

    DeletionSessionResponse cancelSession(UUID projectId, UUID sessionId);
}
