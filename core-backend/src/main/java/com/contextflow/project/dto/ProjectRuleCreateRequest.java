package com.contextflow.project.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProjectRuleCreateRequest {
    @NotBlank private String name;

    @NotNull private String content;

    @JsonSetter(nulls = Nulls.FAIL)
    private RuleEnforcementLevel enforcementLevel = RuleEnforcementLevel.OVERRIDABLE;

    @JsonSetter(nulls = Nulls.FAIL)
    @PositiveOrZero
    @JsonDeserialize(using = PriorityDeserializer.class)
    private Integer priority = 100;

    @JsonProperty("isEnabled")
    @JsonSetter(nulls = Nulls.FAIL)
    private Boolean enabled = true;
}
