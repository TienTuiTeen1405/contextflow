package com.contextflow.admin.settings.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AdminSettingResponse(
        String key,
        BigDecimal value,
        String description,
        UUID updatedByUserId,
        Instant updatedAt) {}
