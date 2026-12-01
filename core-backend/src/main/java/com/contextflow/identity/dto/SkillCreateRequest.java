package com.contextflow.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class SkillCreateRequest {

    private String name;
    private String description;
    private String content;
    private Integer priority;

    @JsonProperty("isEnabled")
    private Boolean isEnabled;

    private UUID sourceTemplateId;
}
