package com.contextflow.project.deletion.service;

import com.contextflow.project.deletion.dto.DeletionAcceptedResponse;
import com.contextflow.project.deletion.dto.ProjectDeletionPreviewResponse;
import com.contextflow.project.deletion.dto.ProjectDeletionRequest;
import java.util.UUID;

public interface ProjectDeletionService {
    ProjectDeletionPreviewResponse preview(UUID projectId);

    DeletionAcceptedResponse initiateDelete(
            UUID projectId, String idempotencyKey, ProjectDeletionRequest request);
}
