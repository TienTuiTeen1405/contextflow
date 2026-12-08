package com.contextflow.context.service;

import java.util.UUID;

public interface ContextBoxRecorder {
    void recordNavigationTarget(
            UUID projectId,
            UUID conversationId,
            String targetKind,
            UUID targetId,
            String summarySnippet);
}
