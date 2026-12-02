package com.contextflow.knowledge.service;

import com.contextflow.knowledge.dto.KnowledgeItemDetailResponse;
import com.contextflow.knowledge.dto.KnowledgeItemListResponse;
import com.contextflow.knowledge.dto.PromoteQuoteRequest;
import java.util.UUID;

public interface KnowledgeItemService {
    KnowledgeItemListResponse list(UUID projectId, String itemType, String query);

    KnowledgeItemDetailResponse get(UUID projectId, UUID itemId);

    void softDelete(UUID projectId, UUID itemId);

    KnowledgeItemDetailResponse promoteQuote(
            UUID projectId, UUID quoteRefId, String idempotencyKey, PromoteQuoteRequest request);
}
