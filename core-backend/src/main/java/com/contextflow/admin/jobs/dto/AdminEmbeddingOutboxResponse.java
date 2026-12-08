package com.contextflow.admin.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AdminEmbeddingOutboxResponse {
    private final UUID id;
    private final UUID projectId;
    private final UUID knowledgeItemId;
    private final UUID chunkId;
    private final UUID indexGenerationId;
    private final long sourceRevision;
    private final String status;
    private final String errorCategory;
    private final int estimatedTokens;
    private final int attemptCount;
    private final Instant nextRetryAt;
    private final String lastErrorCode;
    private final Instant createdAt;
    private final Instant updatedAt;
}
