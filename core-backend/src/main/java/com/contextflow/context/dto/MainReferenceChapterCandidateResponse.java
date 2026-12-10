package com.contextflow.context.dto;

import java.util.UUID;

public record MainReferenceChapterCandidateResponse(
        UUID id,
        UUID mainStageId,
        String title,
        int displayOrder,
        Long startSequenceNo,
        Long endSequenceNo,
        String sourceRevision) {}
