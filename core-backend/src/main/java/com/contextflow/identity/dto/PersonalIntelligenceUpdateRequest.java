package com.contextflow.identity.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class PersonalIntelligenceUpdateRequest {

    private Boolean personalIntelligenceEnabled;
    private String personalProfileText;
    private String personalInstructions;
}
