package com.contextflow.admin.settings.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AdminPlatformSettingResponse {
    private final String settingKey;
    private final JsonNode settingValue;
    private final JsonNode defaultValue;
    private final String description;
    private final boolean configured;
    private final UUID updatedByUserId;
    private final Instant updatedAt;
}
