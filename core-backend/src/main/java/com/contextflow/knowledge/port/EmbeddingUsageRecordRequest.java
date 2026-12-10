package com.contextflow.knowledge.port;

import com.contextflow.knowledge.dto.EmbeddingUsageDto;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmbeddingUsageRecordRequest {
    private UUID providerCallId;
    private UUID correlationId;
    private UUID userId;
    private UUID projectId;
    private UUID conversationId;
    private UUID chunkBatchId;
    private UUID indexGenerationId;
    private String taskType;
    private String model;
    private String providerRequestId;
    private EmbeddingCredentialSnapshot credentialSnapshot;
    private Instant occurredAt;
    private Instant completedAt;
    private String executionStatus;
    private String errorCode;
    private String usageStatus;
    private EmbeddingUsageDto usage;
}
