package com.contextflow.admin.user.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminUserPatchRequest {

    @JsonSetter(nulls = Nulls.FAIL)
    @Pattern(regexp = "USER|ADMIN", message = "Role must be USER or ADMIN.")
    private String role;

    @JsonSetter(nulls = Nulls.FAIL)
    @Pattern(regexp = "ACTIVE|DISABLED", message = "Status must be ACTIVE or DISABLED.")
    private String status;

    @JsonIgnore
    @AssertTrue(message = "Provide role or status.")
    public boolean isPatchValid() {
        return role != null || status != null;
    }
}
