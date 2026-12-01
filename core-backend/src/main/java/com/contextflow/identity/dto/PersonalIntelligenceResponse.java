package com.contextflow.identity.dto;

import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class PersonalIntelligenceResponse {

    private boolean personalIntelligenceEnabled;
    private String personalProfileText;
    private String personalInstructions;
    private List<SkillResponse> personalSkills;
}
