package com.contextflow.admin.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AdminAiJobResponse {
    private final UUID id;
    private final UUID projectId;
    private final UUID initiatedByUserId;
    private final UUID correlationId;
    private final String jobType;
    private final String targetScopeType;
    private final UUID targetScopeId;
    private final String status;
    private final JsonNode resultPayload;
    private final int attemptNumber;
    private final String errorCode;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final Instant finishedAt;
}
