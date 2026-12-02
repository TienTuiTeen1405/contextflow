package com.contextflow.ai.repository;

import com.contextflow.ai.service.QueuedChatInput;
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
public class ClaimedChatRequest {
    private UUID id;
    private UUID userId;
    private UUID projectId;
    private UUID conversationId;
    private UUID mainStageId;
    private UUID subBranchId;
    private UUID epochId;
    private UUID correlationId;
    private UUID workerToken;
    private Instant createdAt;
    private QueuedChatInput queuedInput;
}
