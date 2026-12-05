package com.contextflow.ai.repository;

import com.contextflow.ai.service.GenerationTask;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class GenerationJob {
    private UUID id;
    private UUID projectId;
    private UUID userId;
    private UUID targetId;
    private UUID correlationId;
    private GenerationTask task;
    private UUID workerToken;
    private byte[] fingerprint;
    private ObjectNode payload;
    private String status;
    private String errorCode;
}
