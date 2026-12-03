package com.contextflow.context.dto;

import java.time.Instant;
import java.util.UUID;

public record DualPaneSourceResponse(
        String sourceKind,
        UUID sourceId,
        UUID projectId,
        UUID conversationId,
        UUID mainStageId,
        UUID subBranchId,
        UUID chapterId,
        String title,
        String content,
        String sourceRevision,
        String availabilityStatus,
        String recordStatus,
        String sourceLinkStatus,
        Instant updatedAt) {}
