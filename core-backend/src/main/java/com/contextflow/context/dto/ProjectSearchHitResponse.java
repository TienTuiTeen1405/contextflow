package com.contextflow.context.dto;

import java.time.Instant;
import java.util.UUID;

public record ProjectSearchHitResponse(
        String type,
        String sourceKind,
        UUID id,
        UUID conversationId,
        UUID mainStageId,
        UUID subBranchId,
        String title,
        String snippet,
        String sourceRevision,
        Instant updatedAt) {}
