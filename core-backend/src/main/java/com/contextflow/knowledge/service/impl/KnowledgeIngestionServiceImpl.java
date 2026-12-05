package com.contextflow.knowledge.service.impl;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.knowledge.chunking.KnowledgeChunker;
import com.contextflow.knowledge.chunking.PreChunkingFilter;
import com.contextflow.knowledge.dto.ActiveIndexGenerationDto;
import com.contextflow.knowledge.dto.KnowledgeChunkDraft;
import com.contextflow.knowledge.dto.KnowledgeIngestionResult;
import com.contextflow.knowledge.dto.KnowledgeItemType;
import com.contextflow.knowledge.dto.TurnIngestionRequest;
import com.contextflow.knowledge.repository.KnowledgeIngestionRepository;
import com.contextflow.knowledge.service.KnowledgeIngestionService;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Atomically projects committed MAIN-route turns into knowledge_items, chunked knowledge_chunks
 * (with Pre-Chunking Exclusion for exclude_from_auto_kb quotes), and PENDING embedding_outbox rows.
 */
@Service
@RequiredArgsConstructor
public class KnowledgeIngestionServiceImpl implements KnowledgeIngestionService {
    private final PreChunkingFilter preChunkingFilter;
    private final KnowledgeChunker knowledgeChunker;
    private final KnowledgeIngestionRepository repository;

    @Override
    @Transactional
    public KnowledgeIngestionResult ingestIfStillOnMain(TurnIngestionRequest request) {
        if (!repository.lockLiveMainTurn(
                request.getProjectId(), request.getMainStageId(), request.getTurnId())) {
            return KnowledgeIngestionResult.builder().skipped(true).build();
        }
        return ingestCommittedMainTurn(request);
    }

    @Override
    @Transactional
    public KnowledgeIngestionResult ingestCommittedMainTurn(TurnIngestionRequest request) {
        if (request == null || request.getProjectId() == null || request.getTurnId() == null) {
            throw ApiProblem.invalid("projectId and turnId are required for KB ingestion.");
        }
        // Only MAIN-route turns are auto-projected to Project KB.
        if (request.getSubBranchId() != null) {
            return KnowledgeIngestionResult.builder().skipped(true).build();
        }

        long revision = Math.max(1L, request.getSourceRevision());
        PreChunkingFilter.FilteredTurnContent filtered = preChunkingFilter.filter(request);
        List<KnowledgeChunkDraft> drafts =
                filtered.getProjectedContent().isBlank()
                        ? List.of()
                        : knowledgeChunker.chunk(filtered.getProjectedContent());

        if (drafts.isEmpty()) {
            var deactivatedItemId =
                    repository.deactivateMainTurnKnowledgeItemIfNewerRevision(
                            request.getProjectId(),
                            request.getConversationId(),
                            request.getMainStageId(),
                            request.getTurnId(),
                            revision,
                            request.getTitle());
            if (deactivatedItemId.isPresent()) {
                UUID itemId = deactivatedItemId.get();
                repository.cancelSupersededOutboxItems(request.getProjectId(), itemId, revision);
                repository.deactivateSupersededChunks(request.getProjectId(), itemId, revision);
                return KnowledgeIngestionResult.builder()
                        .knowledgeItemId(itemId)
                        .excludedQuoteCount(filtered.getExcludedQuoteCount())
                        .skipped(false)
                        .build();
            }
            var existingItemId =
                    repository.findMainTurnKnowledgeItemId(
                            request.getProjectId(), request.getTurnId());
            return KnowledgeIngestionResult.builder()
                    .knowledgeItemId(existingItemId.orElse(null))
                    .excludedQuoteCount(filtered.getExcludedQuoteCount())
                    .skipped(true)
                    .build();
        }

        var upsertedOpt =
                repository.upsertMainTurnKnowledgeItem(
                        request.getProjectId(),
                        request.getConversationId(),
                        request.getMainStageId(),
                        request.getTurnId(),
                        revision,
                        request.getTitle(),
                        filtered.getProjectedContent());
        if (upsertedOpt.isEmpty()) {
            var existingItemId =
                    repository.findMainTurnKnowledgeItemId(
                            request.getProjectId(), request.getTurnId());
            return KnowledgeIngestionResult.builder()
                    .knowledgeItemId(existingItemId.orElse(null))
                    .excludedQuoteCount(filtered.getExcludedQuoteCount())
                    .skipped(true)
                    .build();
        }

        ActiveIndexGenerationDto activeGen =
                repository
                        .findActiveIndexGeneration(request.getProjectId())
                        .orElseThrow(() ->
                                ApiProblem.invalid(
                                        "No ACTIVE index generation found for project."));

        KnowledgeIngestionRepository.UpsertedKnowledgeItem upserted = upsertedOpt.get();
        UUID itemId = upserted.getId();
        if (!upserted.isInserted()) {
            // Preserve embedding_outbox -> knowledge_chunks lock order to avoid deadlocks.
            repository.cancelSupersededOutboxItems(request.getProjectId(), itemId, revision);
            repository.deactivateSupersededChunks(request.getProjectId(), itemId, revision);
        }

        List<UUID> chunkIds = new ArrayList<>(drafts.size());
        List<UUID> outboxIds = new ArrayList<>(drafts.size());
        for (KnowledgeChunkDraft draft : drafts) {
            UUID chunkId =
                    repository.insertKnowledgeChunk(
                            request.getProjectId(),
                            itemId,
                            activeGen.getId(),
                            request.getMainStageId(),
                            KnowledgeItemType.MAIN_TURN.name(),
                            revision,
                            draft);
            chunkIds.add(chunkId);

            String contentHash = KnowledgeIngestionRepository.sha256Hex(draft.getContent());
            UUID outboxId =
                    repository.insertOutboxItem(
                            request.getProjectId(),
                            itemId,
                            chunkId,
                            activeGen.getId(),
                            revision,
                            contentHash,
                            draft.getEstimatedTokens());
            outboxIds.add(outboxId);
        }

        return KnowledgeIngestionResult.builder()
                .knowledgeItemId(itemId)
                .indexGenerationId(activeGen.getId())
                .chunkIds(chunkIds)
                .outboxIds(outboxIds)
                .excludedQuoteCount(filtered.getExcludedQuoteCount())
                .skipped(false)
                .build();
    }
}
