package com.contextflow.project.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProjectRulePatchRequest {
    @JsonSetter(nulls = Nulls.FAIL)
    @Pattern(regexp = "(?sU).*\\S.*")
    private String name;

    @JsonSetter(nulls = Nulls.FAIL)
    private String content;

    @JsonSetter(nulls = Nulls.FAIL)
    private RuleEnforcementLevel enforcementLevel;

    @JsonSetter(nulls = Nulls.FAIL)
    @PositiveOrZero
    @JsonDeserialize(using = PriorityDeserializer.class)
    private Integer priority;

    @JsonProperty("isEnabled")
    @JsonSetter(nulls = Nulls.FAIL)
    private Boolean enabled;

    @AssertTrue
    @JsonIgnore
    public boolean isUpdatePresent() {
        return name != null
                || content != null
                || priority != null
                || enabled != null
                || enforcementLevel != null;
    }
}
