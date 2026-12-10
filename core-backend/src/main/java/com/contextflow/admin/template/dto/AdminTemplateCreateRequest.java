package com.contextflow.admin.template.dto;

import com.contextflow.project.dto.RuleEnforcementLevel;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class AdminTemplateCreateRequest {

    @NotNull
    @JsonSetter(nulls = Nulls.FAIL)
    private IntelligenceTemplateType templateType;

    @NotBlank
    @JsonSetter(nulls = Nulls.FAIL)
    private String name;

    private String description;

    @NotBlank
    @JsonSetter(nulls = Nulls.FAIL)
    private String content;

    private RuleEnforcementLevel defaultEnforcementLevel;
}
