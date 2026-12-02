package com.contextflow.knowledge.dto;

import java.time.Instant;
import java.util.UUID;

public record KnowledgeItemResponse(
        UUID id,
        UUID projectId,
        String itemType,
        UUID sourceConversationId,
        UUID sourceStageId,
        UUID sourceTurnId,
        UUID sourceBranchId,
        UUID promotedFromQuoteRefId,
        UUID sourceTombstoneId,
        String sourceTombstoneLabel,
        String sourceLinkStatus,
        long sourceRevision,
        String title,
        String content,
        Instant createdAt,
        Instant updatedAt) {}
