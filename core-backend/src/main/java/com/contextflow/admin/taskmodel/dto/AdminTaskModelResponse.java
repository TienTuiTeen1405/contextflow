package com.contextflow.admin.taskmodel.dto;

import java.time.Instant;
import java.util.UUID;

public record AdminTaskModelResponse(
        String taskType,
        String credentialOwnerScope,
        String apiInterface,
        String primaryModel,
        String fallbackModel,
        boolean enabled,
        UUID updatedByUserId,
        Instant updatedAt) {}
