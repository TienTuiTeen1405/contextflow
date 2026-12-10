package com.contextflow.admin.settings.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminPlatformSettingUpdateRequest {
    @NotNull private JsonNode value;
    private String description;
}
