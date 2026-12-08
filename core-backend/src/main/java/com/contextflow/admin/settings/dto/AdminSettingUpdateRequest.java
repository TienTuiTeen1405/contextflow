package com.contextflow.admin.settings.dto;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record AdminSettingUpdateRequest(@NotNull BigDecimal value) {}
