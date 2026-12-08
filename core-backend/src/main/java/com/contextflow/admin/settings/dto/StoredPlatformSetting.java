package com.contextflow.admin.settings.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class StoredPlatformSetting {
    private final String settingKey;
    private final JsonNode settingValue;
    private final String description;
    private final UUID updatedByUserId;
    private final Instant updatedAt;
}
