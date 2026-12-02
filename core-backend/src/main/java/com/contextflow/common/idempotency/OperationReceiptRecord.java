package com.contextflow.common.idempotency;

import com.fasterxml.jackson.databind.JsonNode;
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
public class OperationReceiptRecord {
    private UUID id;
    private UUID userId;
    private UUID projectId;
    private String operationScope;
    private String idempotencyKey;
    private byte[] payloadHash;
    private int responseStatus;
    private JsonNode resultRef;
    private Instant createdAt;
    private Instant expiresAt;
}
