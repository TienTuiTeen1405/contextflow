package com.contextflow.context.dto;

import java.time.Instant;
import java.util.UUID;

public record ContextBoxItemResponse(
        UUID id,
        UUID projectId,
        UUID conversationId,
        String targetKind,
        UUID targetId,
        String summarySnippet,
        String linkStatus,
        UUID tombstoneId,
        String tombstoneLabel,
        Instant createdAt,
        Instant updatedAt) {}
