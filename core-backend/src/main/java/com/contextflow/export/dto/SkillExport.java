package com.contextflow.export.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Personal or Project Skill. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillExport {
    private UUID id;
    private String name;
    private String description;
    private String content;
    private int priority;

    @JsonProperty("isEnabled")
    private boolean enabled;
}
