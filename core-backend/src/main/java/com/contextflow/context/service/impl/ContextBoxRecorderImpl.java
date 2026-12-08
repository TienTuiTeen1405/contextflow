package com.contextflow.context.service.impl;

import com.contextflow.context.repository.ContextBoxItemRepository;
import com.contextflow.context.service.ContextBoxRecorder;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Normalizes navigation snippets and upserts AVAILABLE entries into {@code context_box_items}. */
@Service
@RequiredArgsConstructor
public class ContextBoxRecorderImpl implements ContextBoxRecorder {
    private static final int MAX_SNIPPET_LENGTH = 240;

    private final ContextBoxItemRepository repository;

    @Override
    public void recordNavigationTarget(
            UUID projectId,
            UUID conversationId,
            String targetKind,
            UUID targetId,
            String summarySnippet) {
        if (projectId == null || targetKind == null || targetId == null) {
            return;
        }
        String normalized = normalizeSnippet(summarySnippet);
        repository.upsert(projectId, conversationId, targetKind, targetId, normalized);
    }

    private static String normalizeSnippet(String raw) {
        if (raw == null) {
            return "";
        }
        String collapsed = raw.trim().replaceAll("\\s+", " ");
        if (collapsed.length() <= MAX_SNIPPET_LENGTH) {
            return collapsed;
        }
        return collapsed.substring(0, MAX_SNIPPET_LENGTH - 3) + "...";
    }
}
