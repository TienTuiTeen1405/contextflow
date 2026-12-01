package com.contextflow.project.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProjectRuleResponse {
    private UUID id;
    private String name;
    private RuleEnforcementLevel enforcementLevel;
    private String content;
    private int priority;

    @JsonProperty("isEnabled")
    private boolean enabled;
}
