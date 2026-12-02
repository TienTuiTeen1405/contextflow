package com.contextflow.knowledge.dto;

import java.time.Instant;
import java.util.UUID;

public record KnowledgeItemDetailResponse(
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
        Instant updatedAt,
        KnowledgeEmbeddingSummary embeddingSummary) {

    public static KnowledgeItemDetailResponse from(
            KnowledgeItemResponse item, KnowledgeEmbeddingSummary embeddingSummary) {
        return new KnowledgeItemDetailResponse(
                item.id(),
                item.projectId(),
                item.itemType(),
                item.sourceConversationId(),
                item.sourceStageId(),
                item.sourceTurnId(),
                item.sourceBranchId(),
                item.promotedFromQuoteRefId(),
                item.sourceTombstoneId(),
                item.sourceTombstoneLabel(),
                item.sourceLinkStatus(),
                item.sourceRevision(),
                item.title(),
                item.content(),
                item.createdAt(),
                item.updatedAt(),
                embeddingSummary);
    }
}
