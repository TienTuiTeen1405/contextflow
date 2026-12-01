package com.contextflow.identity.dto;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum ThemePreference {
    LIGHT,
    DARK,
    SYSTEM;

    @JsonCreator
    public static ThemePreference fromWire(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Theme preference is required.");
        }
        return valueOf(value);
    }
}
