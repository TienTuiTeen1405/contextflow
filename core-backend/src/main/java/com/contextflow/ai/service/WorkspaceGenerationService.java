package com.contextflow.ai.service;

import com.contextflow.ai.dto.*;
import java.util.UUID;

public interface WorkspaceGenerationService {
    JobAcceptedResponse start(
            UUID project,
            UUID conversation,
            UUID stage,
            UUID target,
            GenerationTask task,
            CondenseRequest selection,
            String key);

    WorkspaceJobView get(UUID project, UUID conversation, UUID branch, UUID jobId);

    KnowledgeConfirmationResponse confirm(
            UUID project,
            UUID conversation,
            UUID branch,
            UUID jobId,
            NoteConfirmationRequest request);
}
