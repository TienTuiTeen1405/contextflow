package com.contextflow.context.dto;

import java.time.Instant;
import java.util.UUID;

public record MainReferenceTurnCandidateResponse(
        UUID id,
        UUID mainStageId,
        UUID chapterId,
        long sequenceNo,
        String sourceRevision,
        String previewSnippet,
        Instant createdAt) {}
