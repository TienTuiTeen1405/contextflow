package com.contextflow.identity.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ProfilePatchRequest {

    @JsonSetter(nulls = Nulls.FAIL)
    @Pattern(regexp = "(?sU).*\\S.*")
    private String displayName;

    @JsonSetter(nulls = Nulls.FAIL)
    private ThemePreference themePreference;

    @AssertTrue
    @JsonIgnore
    public boolean isUpdatePresent() {
        return displayName != null || themePreference != null;
    }
}
