package com.contextflow.project.dto;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum RuleEnforcementLevel {
    MANDATORY,
    OVERRIDABLE;

    @JsonCreator
    public static RuleEnforcementLevel fromWireValue(String value) {
        return valueOf(value);
    }
}
