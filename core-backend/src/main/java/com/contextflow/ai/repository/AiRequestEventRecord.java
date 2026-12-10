package com.contextflow.ai.repository;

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
public class AiRequestEventRecord {
    private UUID requestId;
    private long eventId;
    private String eventType;
    private String payloadJson;
    private Instant createdAt;
}
