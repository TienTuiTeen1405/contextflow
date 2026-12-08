package com.contextflow.admin.quota.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminQuotaLimitUpsertRequest {

    @NotNull private QuotaScopeType scopeType;

    private UUID scopeId;

    @Min(0)
    private Long maxMonthlyTokens;

    @Min(0)
    private Integer maxProjectRules;

    @Min(0)
    private Integer maxProjectSkills;

    @Min(0)
    private Long maxStorageBytes;
}
