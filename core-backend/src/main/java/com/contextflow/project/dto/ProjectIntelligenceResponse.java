package com.contextflow.project.dto;

import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProjectIntelligenceResponse {
    private boolean projectIntelligenceEnabled;
    private String projectInformation;
    private List<ProjectRuleResponse> rules;
    private List<ProjectSkillResponse> skills;
}
