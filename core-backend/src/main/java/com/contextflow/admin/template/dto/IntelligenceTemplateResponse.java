package com.contextflow.admin.template.dto;

import com.contextflow.project.dto.RuleEnforcementLevel;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class IntelligenceTemplateResponse {
    UUID id;
    IntelligenceTemplateType templateType;
    String name;
    String description;
    String content;
    RuleEnforcementLevel defaultEnforcementLevel;
    UUID createdByUserId;
    Instant createdAt;
    Instant updatedAt;
}
