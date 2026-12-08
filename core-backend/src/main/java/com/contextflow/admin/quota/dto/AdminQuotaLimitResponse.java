package com.contextflow.admin.quota.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AdminQuotaLimitResponse {
    private final UUID id;
    private final QuotaScopeType scopeType;
    private final UUID scopeId;
    private final Long maxMonthlyTokens;
    private final Integer maxProjectRules;
    private final Integer maxProjectSkills;
    private final Long maxStorageBytes;
    private final UUID updatedByUserId;
    private final Instant updatedAt;
}
