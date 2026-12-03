package com.contextflow.context.service.impl;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.context.dto.ContextBoxListResponse;
import com.contextflow.context.dto.DualPaneSourceResponse;
import com.contextflow.context.dto.MainReferenceCandidatesResponse;
import com.contextflow.context.dto.ProjectSearchResponse;
import com.contextflow.context.repository.ContextBoxItemRepository;
import com.contextflow.context.repository.WorkspaceLookupRepository;
import com.contextflow.context.service.WorkspaceNavigationService;
import com.contextflow.project.service.ProjectService;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class WorkspaceNavigationServiceImpl implements WorkspaceNavigationService {
    private static final Set<String> ALLOWED_SEARCH_TYPES =
            Set.of("TURN", "KB_ITEM", "SOT_RECORD", "CHAPTER");
    private static final Set<String> ALLOWED_SOURCE_KINDS =
            Set.of("MAIN_TURN", "SUB_BRANCH_TURN", "KB_ITEM", "SOT_RECORD", "CHAPTER_SUMMARY");

    private final ProjectService projects;
    private final ContextBoxItemRepository contextBoxRepository;
    private final WorkspaceLookupRepository lookupRepository;

    @Override
    @Transactional(readOnly = true)
    public ContextBoxListResponse listContextBox(UUID projectId, UUID conversationId) {
        projects.requireAccessible(projectId);
        return new ContextBoxListResponse(
                contextBoxRepository.listByProject(projectId, conversationId));
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectSearchResponse search(
            UUID projectId, String query, List<String> types, int limit) {
        projects.requireAccessible(projectId);
        if (query == null || query.isBlank()) {
            throw ApiProblem.invalid("Search query 'q' must not be blank.");
        }
        Set<String> resolvedTypes = resolveSearchTypes(types);
        int boundedLimit = Math.min(50, Math.max(1, limit));
        return new ProjectSearchResponse(
                query.trim(),
                lookupRepository.searchWorkspace(projectId, query, resolvedTypes, boundedLimit));
    }

    @Override
    @Transactional(readOnly = true)
    public MainReferenceCandidatesResponse listMainReferenceCandidates(
            UUID projectId, UUID conversationId) {
        projects.requireAccessible(projectId);
        String convStatus =
                lookupRepository
                        .findConversationStatus(projectId, conversationId)
                        .orElseThrow(ApiProblem::missing);
        if ("DELETING".equals(convStatus)) {
            throw new ApiProblem(
                    ErrorCode.CHAT_SCOPE_LOCKED, "Conversation is currently being deleted.");
        }
        return lookupRepository.findMainReferenceCandidates(projectId, conversationId);
    }

    @Override
    @Transactional(readOnly = true)
    public DualPaneSourceResponse getDualPaneSource(
            UUID projectId, String sourceKind, UUID sourceId) {
        projects.requireAccessible(projectId);
        if (sourceKind == null || !ALLOWED_SOURCE_KINDS.contains(sourceKind)) {
            throw ApiProblem.invalid("Unsupported sourceKind: " + sourceKind);
        }
        return lookupRepository.loadDualPaneSource(projectId, sourceKind, sourceId);
    }

    public static Set<String> resolveSearchTypes(List<String> types) {
        if (types == null || types.isEmpty()) {
            return ALLOWED_SEARCH_TYPES;
        }
        Set<String> resolved = new LinkedHashSet<>();
        for (String raw : types) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String normalized = raw.trim();
            if (!ALLOWED_SEARCH_TYPES.contains(normalized)) {
                throw ApiProblem.invalid("Unsupported search type: " + raw);
            }
            resolved.add(normalized);
        }
        return resolved.isEmpty() ? ALLOWED_SEARCH_TYPES : resolved;
    }
}
