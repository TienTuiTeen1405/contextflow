package com.contextflow.export.dto;

import java.time.Instant;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** PROJECT_CONFIGURATION export: project information, rules and skills. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectConfigurationDocument implements ExportDocument {
    private String exportVersion;
    private Instant exportedAt;
    private ProjectExport project;
    private boolean projectIntelligenceEnabled;
    private String projectInformation;
    private List<RuleExport> rules;
    private List<SkillExport> skills;
}
