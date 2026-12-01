package com.contextflow.project.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProjectCreateRequest {
    @NotBlank private String name;
    private String description;

    @JsonSetter(nulls = Nulls.FAIL)
    @Size(max = 0)
    private List<UUID> ruleTemplateIds;

    @JsonSetter(nulls = Nulls.FAIL)
    @Size(max = 0)
    private List<UUID> skillTemplateIds;
}
