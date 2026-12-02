package com.contextflow.knowledge.service.impl;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.idempotency.OperationReceiptRecord;
import com.contextflow.common.idempotency.OperationReceiptService;
import com.contextflow.identity.service.CurrentUserProvider;
import com.contextflow.knowledge.chunking.KnowledgeChunker;
import com.contextflow.knowledge.dto.ActiveIndexGenerationDto;
import com.contextflow.knowledge.dto.KnowledgeChunkDraft;
import com.contextflow.knowledge.dto.KnowledgeEmbeddingSummary;
import com.contextflow.knowledge.dto.KnowledgeItemDetailResponse;
import com.contextflow.knowledge.dto.KnowledgeItemListResponse;
import com.contextflow.knowledge.dto.KnowledgeItemResponse;
import com.contextflow.knowledge.dto.KnowledgeItemType;
import com.contextflow.knowledge.dto.PromoteQuoteRequest;
import com.contextflow.knowledge.repository.KnowledgeIngestionRepository;
import com.contextflow.knowledge.repository.KnowledgeItemRepository;
import com.contextflow.knowledge.repository.KnowledgeItemRepository.QuoteReferenceRow;
import com.contextflow.knowledge.service.KnowledgeItemService;
import com.contextflow.project.dto.ProjectStatus;
import com.contextflow.project.entity.Project;
import com.contextflow.project.service.ProjectService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class KnowledgeItemServiceImpl implements KnowledgeItemService {
    private static final String SCOPE_PROMOTE = "KB_PROMOTE_QUOTE";
    private static final Duration RECEIPT_TTL = Duration.ofHours(24);
    private static final int MAX_DERIVED_TITLE_LEN = 80;
    private static final Set<String> ALLOWED_ITEM_TYPES =
            Set.of("MAIN_TURN", "SUB_BRANCH_SELECTION", "CONDENSED_CONTEXT_NOTE", "PROMOTED_QUOTE");

    private final KnowledgeItemRepository repository;
    private final KnowledgeIngestionRepository ingestionRepository;
    private final KnowledgeChunker knowledgeChunker;
    private final ProjectService projects;
    private final CurrentUserProvider currentUserProvider;
    private final OperationReceiptService receiptService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    @Override
    @Transactional(readOnly = true)
    public KnowledgeItemListResponse list(UUID projectId, String itemType, String query) {
        projects.requireAccessible(projectId);
        String normalizedType = null;
        if (itemType != null && !itemType.isBlank()) {
            normalizedType = itemType.trim();
            if (!ALLOWED_ITEM_TYPES.contains(normalizedType)) {
                throw ApiProblem.invalid("Unsupported itemType: " + itemType);
            }
        }
        return new KnowledgeItemListResponse(
                repository.listActive(projectId, normalizedType, query));
    }

    @Override
    @Transactional(readOnly = true)
    public KnowledgeItemDetailResponse get(UUID projectId, UUID itemId) {
        projects.requireAccessible(projectId);
        return loadDetail(projectId, itemId);
    }

    @Override
    @Transactional
    public void softDelete(UUID projectId, UUID itemId) {
        Project project = projects.requireAccessibleForUpdate(projectId);
        if (project.getStatus() == ProjectStatus.ARCHIVED) {
            throw ApiProblem.invalid("Archived projects cannot be edited.");
        }
        repository.lockActiveForDelete(projectId, itemId).orElseThrow(ApiProblem::missing);
        // Preserve embedding_outbox -> knowledge_chunks lock order to avoid deadlocks with worker.
        repository.cancelOpenOutboxForItem(projectId, itemId);
        repository.deactivateAllChunksForItem(projectId, itemId);
        repository.softDeleteItem(projectId, itemId);
    }

    @Override
    public KnowledgeItemDetailResponse promoteQuote(
            UUID projectId, UUID quoteRefId, String idempotencyKey, PromoteQuoteRequest request) {
        UUID userId = currentUserProvider.getCurrentUserId();
        String validKey = receiptService.requireValidKey(idempotencyKey);
        Map<String, Object> hashPayload = new LinkedHashMap<>();
        hashPayload.put("projectId", projectId);
        hashPayload.put("quoteRefId", quoteRefId);
        hashPayload.put("request", request);
        byte[] payloadHash = receiptService.canonicalHash(hashPayload);

        Optional<OperationReceiptRecord> replay =
                receiptService.findReplay(userId, SCOPE_PROMOTE, validKey, payloadHash);
        if (replay.isPresent()) {
            projects.requireAccessible(projectId);
            return deserializeDetail(replay.get());
        }

        return transactionTemplate.execute(status -> {
            Project project = projects.requireAccessibleForUpdate(projectId);
            if (project.getStatus() == ProjectStatus.ARCHIVED) {
                throw ApiProblem.invalid("Archived projects cannot be edited.");
            }
            if (!Boolean.TRUE.equals(request.getUserConfirmed())) {
                throw ApiProblem.invalid("userConfirmed must be true.");
            }

            QuoteReferenceRow quote =
                    repository
                            .findQuoteReference(projectId, quoteRefId)
                            .orElseThrow(ApiProblem::missing);
            String snapshotText = quote.snapshotText();
            if (snapshotText == null || snapshotText.isBlank()) {
                throw ApiProblem.invalid("Quote snapshot is empty and cannot be promoted.");
            }

            String title = resolvePromoteTitle(request.getTitle(), snapshotText);
            Optional<UUID> insertedId =
                    repository.insertPromotedQuoteIfAbsent(
                            projectId,
                            quote.conversationId(),
                            quote.turnId(),
                            quoteRefId,
                            quote.tombstoneId(),
                            title,
                            snapshotText);

            UUID itemId;
            if (insertedId.isPresent()) {
                itemId = insertedId.get();
                indexPromotedQuote(projectId, itemId, snapshotText);
            } else {
                itemId =
                        repository
                                .findActivePromotedQuoteId(projectId, quoteRefId)
                                .orElseThrow(() ->
                                        new IllegalStateException(
                                                "Active promoted quote disappeared."));
            }

            KnowledgeItemDetailResponse detail = loadDetail(projectId, itemId);
            receiptService.recordReceipt(
                    userId,
                    projectId,
                    SCOPE_PROMOTE,
                    validKey,
                    payloadHash,
                    201,
                    detail,
                    RECEIPT_TTL);
            return detail;
        });
    }

    public static String resolvePromoteTitle(String requestedTitle, String snapshotText) {
        if (requestedTitle != null && !requestedTitle.isBlank()) {
            return requestedTitle.trim();
        }
        if (snapshotText != null) {
            String firstLine =
                    snapshotText
                            .lines()
                            .map(String::trim)
                            .filter(line -> !line.isEmpty())
                            .findFirst()
                            .orElse("");
            if (!firstLine.isEmpty()) {
                return firstLine.length() > MAX_DERIVED_TITLE_LEN
                        ? firstLine.substring(0, MAX_DERIVED_TITLE_LEN)
                        : firstLine;
            }
        }
        return "Promoted Quote";
    }

    private void indexPromotedQuote(UUID projectId, UUID itemId, String snapshotText) {
        List<KnowledgeChunkDraft> drafts = knowledgeChunker.chunk(snapshotText);
        if (drafts.isEmpty()) {
            return;
        }
        ActiveIndexGenerationDto activeGen =
                ingestionRepository
                        .findActiveIndexGeneration(projectId)
                        .orElseThrow(() ->
                                ApiProblem.invalid(
                                        "No ACTIVE index generation found for project."));
        for (KnowledgeChunkDraft draft : drafts) {
            UUID chunkId =
                    ingestionRepository.insertKnowledgeChunk(
                            projectId,
                            itemId,
                            activeGen.getId(),
                            null,
                            KnowledgeItemType.PROMOTED_QUOTE.name(),
                            1L,
                            draft);
            String contentHash = KnowledgeIngestionRepository.sha256Hex(draft.getContent());
            ingestionRepository.insertOutboxItem(
                    projectId,
                    itemId,
                    chunkId,
                    activeGen.getId(),
                    1L,
                    contentHash,
                    draft.getEstimatedTokens());
        }
    }

    private KnowledgeItemDetailResponse loadDetail(UUID projectId, UUID itemId) {
        KnowledgeItemResponse item =
                repository.findActiveById(projectId, itemId).orElseThrow(ApiProblem::missing);
        KnowledgeEmbeddingSummary summary =
                repository.loadEmbeddingSummary(projectId, itemId, item.sourceRevision());
        return KnowledgeItemDetailResponse.from(item, summary);
    }

    private KnowledgeItemDetailResponse deserializeDetail(OperationReceiptRecord record) {
        try {
            return objectMapper.treeToValue(
                    record.getResultRef(), KnowledgeItemDetailResponse.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to deserialize Promote Quote receipt.", ex);
        }
    }
}
