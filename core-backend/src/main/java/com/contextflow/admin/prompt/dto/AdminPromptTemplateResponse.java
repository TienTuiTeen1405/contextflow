package com.contextflow.admin.prompt.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class AdminPromptTemplateResponse {
    UUID id;
    PromptTaskType taskType;
    int version;
    String name;
    String templateBody;

    @JsonProperty("isActive")
    boolean active;

    UUID updatedByUserId;
    Instant createdAt;
}
