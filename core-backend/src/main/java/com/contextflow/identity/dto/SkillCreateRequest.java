package com.contextflow.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class SkillCreateRequest {

    @JsonSetter(nulls = Nulls.FAIL)
    private String name;

    private String description;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private boolean descriptionPresent;

    @JsonSetter(nulls = Nulls.FAIL)
    private String content;

    @JsonSetter(nulls = Nulls.FAIL)
    @PositiveOrZero
    @JsonDeserialize(using = StrictIntegerPriorityDeserializer.class)
    private Integer priority = 100;

    @JsonProperty("isEnabled")
    @JsonSetter(nulls = Nulls.FAIL)
    private Boolean enabled = true;

    private UUID sourceTemplateId;

    public void setDescription(String description) {
        this.description = description;
        this.descriptionPresent = true;
    }

    public boolean hasDescription() {
        return descriptionPresent;
    }
}
