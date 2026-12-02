package com.contextflow.knowledge.dto;

public record KnowledgeEmbeddingSummary(
        String embeddingStatus,
        int totalChunks,
        int embeddedChunks,
        int pendingChunks,
        int failedOrBlockedChunks,
        String lastErrorCode) {}
