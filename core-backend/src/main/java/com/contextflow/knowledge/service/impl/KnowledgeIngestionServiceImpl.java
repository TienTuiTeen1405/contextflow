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
import java.util.Optional;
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

        return insertChunksAndOutbox(
                request.getProjectId(),
                request.getMainStageId(),
                itemId,
                activeGen.getId(),
                revision,
                drafts,
                filtered.getExcludedQuoteCount());
    }

    @Override
    @Transactional
    public KnowledgeIngestionResult reingestDistilledMainTurn(
            UUID projectId,
            UUID mainStageId,
            UUID turnId,
            long baseSourceRevision,
            String title,
            String distilledContent) {
        if (projectId == null
                || mainStageId == null
                || turnId == null
                || title == null
                || title.isBlank()
                || distilledContent == null
                || distilledContent.isBlank()) {
            return KnowledgeIngestionResult.builder().skipped(true).build();
        }
        if (!repository.lockLiveMainTurn(projectId, mainStageId, turnId)) {
            return KnowledgeIngestionResult.builder().skipped(true).build();
        }

        String trimmedTitle = title.trim();
        String trimmedContent = distilledContent.trim();
        List<KnowledgeChunkDraft> drafts = knowledgeChunker.chunk(trimmedContent);
        if (drafts.isEmpty()) {
            return KnowledgeIngestionResult.builder().skipped(true).build();
        }

        long nextRevision = Math.max(1L, baseSourceRevision) + 1L;
        Optional<UUID> updatedId =
                repository.updateLiveMainTurnDistilledContent(
                        projectId, turnId, nextRevision, trimmedTitle, trimmedContent);
        if (updatedId.isEmpty()) {
            return KnowledgeIngestionResult.builder().skipped(true).build();
        }

        Optional<ActiveIndexGenerationDto> activeGenOpt =
                repository.findActiveIndexGeneration(projectId);
        if (activeGenOpt.isEmpty()) {
            return KnowledgeIngestionResult.builder().skipped(true).build();
        }
        UUID itemId = updatedId.get();
        UUID indexGenerationId = activeGenOpt.get().getId();
        repository.cancelSupersededOutboxItems(projectId, itemId, nextRevision);
        repository.deactivateSupersededChunks(projectId, itemId, nextRevision);

        return insertChunksAndOutbox(
                projectId, mainStageId, itemId, indexGenerationId, nextRevision, drafts, 0);
    }

    private KnowledgeIngestionResult insertChunksAndOutbox(
            UUID projectId,
            UUID mainStageId,
            UUID itemId,
            UUID indexGenerationId,
            long revision,
            List<KnowledgeChunkDraft> drafts,
            int excludedQuoteCount) {
        List<UUID> chunkIds = new ArrayList<>(drafts.size());
        List<UUID> outboxIds = new ArrayList<>(drafts.size());
        for (KnowledgeChunkDraft draft : drafts) {
            UUID chunkId =
                    repository.insertKnowledgeChunk(
                            projectId,
                            itemId,
                            indexGenerationId,
                            mainStageId,
                            KnowledgeItemType.MAIN_TURN.name(),
                            revision,
                            draft);
            chunkIds.add(chunkId);

            String contentHash = KnowledgeIngestionRepository.sha256Hex(draft.getContent());
            UUID outboxId =
                    repository.insertOutboxItem(
                            projectId,
                            itemId,
                            chunkId,
                            indexGenerationId,
                            revision,
                            contentHash,
                            draft.getEstimatedTokens());
            outboxIds.add(outboxId);
        }

        return KnowledgeIngestionResult.builder()
                .knowledgeItemId(itemId)
                .indexGenerationId(indexGenerationId)
                .chunkIds(chunkIds)
                .outboxIds(outboxIds)
                .excludedQuoteCount(excludedQuoteCount)
                .skipped(false)
                .build();
    }
}
