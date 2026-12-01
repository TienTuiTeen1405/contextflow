package com.contextflow.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class SkillCreateRequest {

    @NotBlank
    @JsonSetter(nulls = Nulls.FAIL)
    private String name;

    private String description;

    @NotBlank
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
}
