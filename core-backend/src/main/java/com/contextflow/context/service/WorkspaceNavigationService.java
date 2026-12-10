package com.contextflow.context.service;

import com.contextflow.context.dto.ContextBoxListResponse;
import com.contextflow.context.dto.DualPaneSourceResponse;
import com.contextflow.context.dto.MainReferenceCandidatesResponse;
import com.contextflow.context.dto.ProjectSearchResponse;
import java.util.List;
import java.util.UUID;

public interface WorkspaceNavigationService {
    ContextBoxListResponse listContextBox(UUID projectId, UUID conversationId);

    ProjectSearchResponse search(UUID projectId, String query, List<String> types, int limit);

    MainReferenceCandidatesResponse listMainReferenceCandidates(
            UUID projectId, UUID conversationId);

    DualPaneSourceResponse getDualPaneSource(UUID projectId, String sourceKind, UUID sourceId);
}
