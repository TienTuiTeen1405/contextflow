package com.contextflow.identity.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class PersonalIntelligenceUpdateRequest {

    @NotNull
    @JsonSetter(nulls = Nulls.FAIL)
    private Boolean personalIntelligenceEnabled;

    private String personalProfileText;
    private String personalInstructions;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private boolean personalProfileTextPresent;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private boolean personalInstructionsPresent;

    public void setPersonalProfileText(String personalProfileText) {
        this.personalProfileText = personalProfileText;
        this.personalProfileTextPresent = true;
    }

    public boolean hasPersonalProfileText() {
        return personalProfileTextPresent;
    }

    public void setPersonalInstructions(String personalInstructions) {
        this.personalInstructions = personalInstructions;
        this.personalInstructionsPresent = true;
    }

    public boolean hasPersonalInstructions() {
        return personalInstructionsPresent;
    }
}
