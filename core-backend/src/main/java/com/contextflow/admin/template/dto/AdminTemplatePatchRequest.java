package com.contextflow.admin.template.dto;

import com.contextflow.project.dto.RuleEnforcementLevel;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class AdminTemplatePatchRequest {

    @JsonSetter(nulls = Nulls.FAIL)
    private String name;

    private String description;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private boolean descriptionPresent;

    @JsonSetter(nulls = Nulls.FAIL)
    private String content;

    @JsonSetter(nulls = Nulls.FAIL)
    private RuleEnforcementLevel defaultEnforcementLevel;

    public void setDescription(String description) {
        this.description = description;
        this.descriptionPresent = true;
    }

    public boolean hasDescription() {
        return descriptionPresent;
    }

    public boolean isUpdatePresent() {
        return name != null
                || descriptionPresent
                || content != null
                || defaultEnforcementLevel != null;
    }
}
