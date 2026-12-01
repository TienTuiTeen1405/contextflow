package com.contextflow.identity.dto;

import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UserProfileResponse {

    private UUID id;
    private String email;
    private String displayName;
    private UserRole role;
    private UserStatus status;
    private ThemePreference themePreference;
    private boolean hasLocalPassword;
    private boolean personalIntelligenceEnabled;
}
