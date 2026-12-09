package com.contextflow.knowledge.service;

import com.contextflow.knowledge.dto.KnowledgeIngestionResult;
import com.contextflow.knowledge.dto.TurnIngestionRequest;
import java.util.UUID;

public interface KnowledgeIngestionService {
    KnowledgeIngestionResult ingestIfStillOnMain(TurnIngestionRequest request);

    KnowledgeIngestionResult ingestCommittedMainTurn(TurnIngestionRequest request);

    KnowledgeIngestionResult reingestDistilledMainTurn(
            UUID projectId,
            UUID mainStageId,
            UUID turnId,
            long baseSourceRevision,
            String title,
            String distilledContent);
}
