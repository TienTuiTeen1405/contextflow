package com.contextflow.export.dto;

import java.time.Instant;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** PERSONAL_INTELLIGENCE export of the current user. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PersonalIntelligenceDocument implements ExportDocument {
    private String exportVersion;
    private Instant exportedAt;
    private boolean personalIntelligenceEnabled;
    private String personalProfileText;
    private String personalInstructions;
    private List<SkillExport> personalSkills;
}
