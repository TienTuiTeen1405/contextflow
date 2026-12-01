package com.contextflow.project.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.AssertTrue;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProjectIntelligenceUpdateRequest {
    @JsonSetter(nulls = Nulls.FAIL)
    private Boolean projectIntelligenceEnabled;

    private String projectInformation;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private boolean informationPresent;

    public void setProjectInformation(String projectInformation) {
        this.projectInformation = projectInformation;
        informationPresent = true;
    }

    public boolean hasProjectInformation() {
        return informationPresent;
    }

    @AssertTrue
    @JsonIgnore
    public boolean isUpdatePresent() {
        return projectIntelligenceEnabled != null || hasProjectInformation();
    }
}
