package com.contextflow.context.dto;

import java.util.List;
import java.util.UUID;

public record MainReferenceStageCandidateResponse(
        UUID id,
        UUID parentStageId,
        int stageOrder,
        String title,
        String status,
        List<MainReferenceChapterCandidateResponse> chapters,
        List<MainReferenceTurnCandidateResponse> turns) {}
