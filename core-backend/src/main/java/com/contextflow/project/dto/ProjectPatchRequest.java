package com.contextflow.project.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProjectPatchRequest {
    @JsonSetter(nulls = Nulls.FAIL)
    private String name;

    private String description;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private boolean descriptionPresent;

    @JsonSetter(nulls = Nulls.FAIL)
    @Size(max = 0)
    private List<UUID> ruleTemplateIds;

    @JsonSetter(nulls = Nulls.FAIL)
    @Size(max = 0)
    private List<UUID> skillTemplateIds;

    public void setDescription(String description) {
        this.description = description;
        this.descriptionPresent = true;
    }

    public boolean hasDescription() {
        return descriptionPresent;
    }
}
